package io.github.alexiaxaxa.orbitfeed;

import android.content.Context;
import android.text.Html;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.util.*;
import java.util.regex.*;
import java.time.*;
import java.time.format.*;
import org.json.*;

final class XSource {
    static final String[] HOST={"nitter.netbub.com","nitter.mizuki.st"};
    static final Pattern POST=Pattern.compile("^https?://[^/]+/([A-Za-z0-9_]{1,15})/status/(\\d{1,20})(?:[?#/].*)?$");
    static final int LIMIT=6;
    static String names(String input){
        LinkedHashMap<String,String> names=new LinkedHashMap<>();
        for(String raw:input.trim().split("[,;\\s]+")){
            String name=raw.replaceFirst("(?i)^https?://(?:www\\.)?(?:x|twitter)\\.com/","").replaceFirst("^@","").replaceFirst("[/?#].*$","");
            if(!name.matches("[A-Za-z0-9_]{1,15}"))throw new IllegalArgumentException("Check the handle or profile URL");
            names.put(name.toLowerCase(Locale.ROOT),name);
        }
        if(names.size()>LIMIT)throw new IllegalArgumentException("Up to six accounts per widget");
        return String.join(",",names.values());
    }
    static class Post {
        final String name,id,text; final long time;
        final List<String> media;
        final XProfile profile;
        Post(String n,String i,String s,long t){this(n,i,s,t,Collections.emptyList());}
        Post(String n,String i,String s,long t,List<String> images){this(n,i,s,t,images,null);}
        Post(String n,String i,String s,long t,List<String> images,XProfile owner){
            name=n;id=i;text=s;time=t;media=images;profile=owner;
        }
        String label(){return profile==null||profile.display.isEmpty()?name:profile.display;}
        String avatar(){return profile==null?"":profile.avatar;}
        String link(){return "https://x.com/"+name+"/status/"+id;}
    }
    static List<Post> parse(String xml,String author)throws Exception{
        if(xml.contains("<!DOCTYPE")||xml.contains("<!ENTITY"))throw new IOException();
        XmlPullParser p=Xml.newPullParser();p.setInput(new StringReader(xml));
        List<Post> result=new ArrayList<>();String title="",date="",link="",description="";
        boolean channel=false,inside=false;
        String feedTitle="",avatar="";
        int channelDepth=-1,imageDepth=-1;
        for(int e=p.getEventType();e!=XmlPullParser.END_DOCUMENT;e=p.next()){
            String tag=p.getName();
            if(e==XmlPullParser.START_TAG){
                if("channel".equals(tag)){channel=true;channelDepth=p.getDepth();}
                if("item".equals(tag)){inside=true;title=date=link=description="";continue;}
                if(!inside){
                    if(p.getDepth()==channelDepth+1){
                        if("title".equals(tag))feedTitle=p.nextText();
                        else if("image".equals(tag))imageDepth=p.getDepth();
                    }else if(imageDepth>=0&&p.getDepth()==imageDepth+1&&"url".equals(tag))avatar=p.nextText().trim();
                    continue;
                }
                if("title".equals(tag))title=p.nextText();
                else if("description".equals(tag))description=p.nextText();
                else if("link".equals(tag))link=p.nextText().trim();
                else if("pubDate".equals(tag))date=p.nextText().trim();
            }else if(e==XmlPullParser.END_TAG&&"image".equals(tag)){
                imageDepth=-1;
            }else if(e==XmlPullParser.END_TAG&&"item".equals(tag)){
                inside=false;Matcher m=POST.matcher(link);
                if(!m.matches()||!author.equalsIgnoreCase(m.group(1)))continue;
                if(title.startsWith("RT by @")||title.startsWith("R to @"))continue;
                try{
                    long ms=ZonedDateTime.parse(date,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();
                    String s=title.contains("&")?Html.fromHtml(title.replace("<","&lt;"),Html.FROM_HTML_MODE_COMPACT).toString():title;
                    s=s.replaceAll("\\s+"," ").trim();
                    if(s.isEmpty())s="Media · Open post";
                    if(s.length()>750)s=s.substring(0,749)+"…";
                    result.add(new Post(author,m.group(2),s,ms,XMedia.parse(description)));
                }catch(DateTimeException ignored){}
            }
        }
        if(!channel)throw new IOException();
        XProfile profile=XProfile.parse(author,feedTitle,avatar);
        result.replaceAll(post->new Post(post.name,post.id,post.text,post.time,post.media,profile));
        return result;
    }
    static List<Post> decode(String source){
        List<Post> out=new ArrayList<>();
        Map<String,XProfile> profiles=new HashMap<>();
        try{JSONArray array=new JSONArray(source);
            for(int i=0;i<array.length();i++){
                JSONArray r=array.getJSONArray(i);
                String name=r.getString(0);
                if(!name.matches("[a-zA-Z0-9_]{1,15}")||!r.getString(1).matches("[0-9]{1,20}"))continue;
                String key=name.toLowerCase(Locale.ROOT);
                if(r.length()>5)profiles.put(key,new XProfile(r.optString(5),r.optString(6)));
                out.add(new Post(name,r.getString(1),r.getString(2),r.getLong(3),XMedia.decode(r.optJSONArray(4)),profiles.get(key)));
            }
        }catch(JSONException ignored){}
        return out;
    }
    static final Comparator<Post> NEWEST=Comparator.comparingLong((Post p)->p.time)
        .thenComparingInt(p->p.id.length()).thenComparing(p->p.id).reversed();
    static String merge(String names,String previous,List<Post> fresh){
        Set<String> allowed=new HashSet<>(Arrays.asList(names.toLowerCase(Locale.ROOT).split(",")));
        Map<String,Post> unique=new HashMap<>();
        List<Post> all=decode(previous);all.addAll(fresh);
        Map<String,XProfile> profiles=new HashMap<>();
        for(Post post:all){
            String key=post.name.toLowerCase(Locale.ROOT);
            if(!allowed.contains(key))continue;
            if(post.profile!=null)profiles.put(key,post.profile);
            unique.put(post.id,post);
        }
        all=new ArrayList<>(unique.values());all.sort(NEWEST);
        Map<String,Integer> count=new HashMap<>();JSONArray data=new JSONArray();
        for(Post post:all){
            String key=post.name.toLowerCase(Locale.ROOT);int n=count.getOrDefault(key,0);
            if(n>=16)continue;
            count.put(key,n+1);
            JSONArray row=new JSONArray().put(post.name).put(post.id).put(post.text).put(post.time);
            // The first row for each author carries their current profile, including for older posts.
            XProfile owner=n==0?profiles.get(key):null;
            if(!post.media.isEmpty()||owner!=null)row.put(new JSONArray(post.media));
            if(owner!=null)row.put(owner.display).put(owner.avatar);
            data.put(row);
        }
        return data.toString();
    }
    static List<Post> download(String host,String author)throws Exception{
        if(!author.matches("[a-zA-Z0-9_]{1,15}"))throw new IOException();
        HttpsURLConnection con=(HttpsURLConnection)new URL("https://"+host+"/"+author+"/rss").openConnection();
        con.setInstanceFollowRedirects(false);con.setConnectTimeout(4000);con.setReadTimeout(5000);
        con.setRequestProperty("User-Agent","OrbitFeed/1.0 (Android RSS reader)");
        con.setRequestProperty("Accept","application/rss+xml, application/xml, text/xml, */*");
        try{
            if(con.getResponseCode()!=200)throw new IOException("HTTP "+con.getResponseCode());
            try(InputStream in=con.getInputStream();ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];long start=android.os.SystemClock.elapsedRealtime();
                for(int n;(n=in.read(buffer))!=-1;){
                    if(Thread.currentThread().isInterrupted()||data.size()+n>650000||android.os.SystemClock.elapsedRealtime()-start>8500)throw new IOException();
                    data.write(buffer,0,n);
                }
                return parse(data.toString("UTF-8"),author);
            }
        }finally{con.disconnect();}
    }
    static final Map<String,List<Post>> recent=new LinkedHashMap<>();
    static final Map<String,Long> fetched=new HashMap<>();
    static List<Post> read(String author,boolean manual)throws Exception{
        String key=author.toLowerCase(Locale.ROOT);long now=android.os.SystemClock.elapsedRealtime();
        synchronized(recent){
            if(!manual&&recent.containsKey(key)&&now-fetched.get(key)<90000)return recent.get(key);
        }
        Exception last=new IOException();
        for(String host:HOST){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            try{
                List<Post> result=download(host,author);
                if(result.isEmpty())continue;
                synchronized(recent){
                    if(recent.size()>=24){String first=recent.keySet().iterator().next();recent.remove(first);fetched.remove(first);}
                    recent.put(key,result);fetched.put(key,now);
                }
                return result;
            }catch(Exception e){last=e;}
        }
        throw last;
    }
    static void update(Context c,int slot,Board.Tile tile,boolean manual){
        List<Post> posts=new ArrayList<>();List<String> errors=new ArrayList<>();
        String names=tile.target;
        for(String name:names.split(",")){
            if(Thread.currentThread().isInterrupted())return;
            try{posts.addAll(read(name,manual));}catch(Exception e){errors.add("@"+name);}
        }
        if(Thread.currentThread().isInterrupted())return;
        boolean changed;
        synchronized(Board.class){
            Board b=Board.read(c,slot);Board.Tile t=b.find(tile.key);
            if(t==null||!t.type.equals("xfeed")||!t.target.equals(names))return;
            String value=merge(names,t.path,posts);
            String issue=errors.isEmpty()?"":"No recent data for "+String.join(", ",errors);
            changed=!value.equals(t.path)||!issue.equals(t.unit);
            t.path=value;t.checked=System.currentTimeMillis();
            t.unit=issue;
            if(!posts.isEmpty())t.stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM HH:mm"));
            b.save(c,slot);
            android.util.Log.i("OrbitFeed",posts.isEmpty()?"Feed unavailable":"Feed committed");
        }
        if(changed)BoardProvider.refresh(c,slot);
    }
}
