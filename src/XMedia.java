package io.github.alexiaxaxa.orbitfeed;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.util.LruCache;
import java.io.*;
import java.net.URL;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONArray;

final class XMedia {
    // Store only validated CDN paths. Neither RSS nor saved posts can specify a request host.
    static final int MAX_IMAGES=16;
    static final Pattern TAG=Pattern.compile("(?i)<(?:img|video)\\b[^>]*?\\s(?:src|poster)\\s*=\\s*[\"']https://pbs\\.twimg\\.com/([^\"'\\s<>]+)[\"']");
    static final Pattern KEY=Pattern.compile("(?:media|tweet_video_thumb|(?:ext_tw_video_thumb|amplify_video_thumb)/[0-9]{1,22}/(?:pu/)?img)/[A-Za-z0-9_-]{1,100}");
    static List<String> parse(String html){
        List<String> result=new ArrayList<>();
        Matcher matcher=TAG.matcher(html);
        while(result.size()<MAX_IMAGES&&matcher.find()){
            String path=matcher.group(1).split("\\?",2)[0].replaceFirst("(?i)\\.(?:png|webp|jpe?g)(?::[a-z]+)?$","");
            if(KEY.matcher(path).matches()&&!result.contains(path))result.add(path);
        }
        return result;
    }
    static List<String> decode(JSONArray data){
        if(data==null)return Collections.emptyList();
        List<String> result=new ArrayList<>();
        for(int i=0;i<Math.min(MAX_IMAGES,data.length());i++){
            String path=data.optString(i);
            if(KEY.matcher(path).matches()&&!result.contains(path))result.add(path);
        }
        return result;
    }
    static boolean video(String path){return !path.startsWith("media/");}
    static final ExecutorService queue=Executors.newFixedThreadPool(2);
    static final LruCache<String,Bitmap> memory=new LruCache<String,Bitmap>(6*1024*1024){
        protected int sizeOf(String key,Bitmap image){return image.getAllocationByteCount();}
    };
    static final Map<String,FutureTask<Bitmap>> pending=new ConcurrentHashMap<>();
    static final LruCache<String,Long> failures=new LruCache<>(100);
    static File file(Context c,String key){
        return new File(new File(c.getCacheDir(),"xthumbs"),key.replace('/','.')+".jpg");
    }
    static Bitmap cached(Context c,String key){
        Bitmap b=memory.get(key);
        if(b!=null)return b;
        File f=file(c,key);
        if(!f.isFile())return null;
        b=BitmapFactory.decodeFile(f.getPath());
        if(b!=null){memory.put(key,b);f.setLastModified(System.currentTimeMillis());}
        return b;
    }
    private static synchronized void save(Context c,String key,Bitmap b)throws IOException{
        File dest=file(c,key),dir=dest.getParentFile();
        if(!dir.isDirectory()&&!dir.mkdirs())return;
        File temp=File.createTempFile("photo",".part",dir);
        try{
            try(FileOutputStream stream=new FileOutputStream(temp)){
                if(!b.compress(Bitmap.CompressFormat.JPEG,86,stream))return;
            }
            if(!temp.renameTo(dest))return;
        }finally{if(temp.exists())temp.delete();}
        File[] files=dir.listFiles();if(files==null)return;
        long bytes=0;
        for(File f:files)bytes+=f.length();
        if(bytes<=16*1024*1024)return;
        Arrays.sort(files,Comparator.comparingLong(File::lastModified));
        for(File f:files){
            long length=f.length();if(f.delete())bytes-=length;
            if(bytes<=14*1024*1024)break;
        }
    }
    private static Bitmap download(String key)throws IOException{
        boolean avatar=XProfile.valid(key);
        if(!avatar&&!KEY.matcher(key).matches())throw new IOException();
        URL url=new URL("https://pbs.twimg.com/"+key+(avatar?"":"?format=jpg&name=small"));
        HttpsURLConnection con=(HttpsURLConnection)url.openConnection();
        con.setInstanceFollowRedirects(false);con.setConnectTimeout(3200);con.setReadTimeout(3800);
        con.setRequestProperty("User-Agent","OrbitFeed/1.0 (Android RSS reader)");
        byte[] data;
        long start=SystemClock.elapsedRealtime();
        try{
            if(con.getResponseCode()!=200||con.getContentLength()>1200000)throw new IOException();
            try(InputStream in=con.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;){
                    if(Thread.currentThread().isInterrupted()||out.size()+n>1200000||SystemClock.elapsedRealtime()-start>6000)throw new IOException();
                    out.write(buf,0,n);
                }
                data=out.toByteArray();
            }
        }finally{con.disconnect();}
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(data,0,data.length,opts);
        if(opts.outWidth<=0||opts.outHeight<=0||Math.max(opts.outWidth,opts.outHeight)>2048)throw new IOException();
        opts.inJustDecodeBounds=false;opts.inSampleSize=1;
        while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>800)opts.inSampleSize*=2;
        Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length,opts);
        if(b==null)throw new IOException();
        if(avatar&&Math.max(b.getWidth(),b.getHeight())>96)b=Bitmap.createScaledBitmap(b,96,96,true);
        return b;
    }
    static Bitmap load(Context c,String key){
        FutureTask<Bitmap> task=new FutureTask<>(()->{
            Bitmap b=cached(c,key);
            if(b!=null)return b;
            Long failed=failures.get(key);
            if(failed!=null&&SystemClock.elapsedRealtime()-failed<180000)return null;
            try{b=download(key);}catch(IOException|RuntimeException ex){failures.put(key,SystemClock.elapsedRealtime());return null;}
            memory.put(key,b);
            try{save(c,key,b);}catch(IOException ignored){}
            return b;
        });
        FutureTask<Bitmap> other=pending.putIfAbsent(key,task);
        try{
            if(other==null)task.run();
            return (other==null?task:other).get();
        }catch(InterruptedException e){Thread.currentThread().interrupt();return null;}
        catch(ExecutionException e){return null;}
        finally{if(other==null)pending.remove(key,task);}
    }
    // One cover per author first. Bound network work to the existing refresh job.
    static boolean warm(Context c,Board.Tile tile){
        List<XSource.Post> posts=XSource.decode(tile.path);
        Set<String> seen=new HashSet<>(),covers=new LinkedHashSet<>();
        for(XSource.Post p:posts)if(!p.media.isEmpty()&&seen.add(p.name.toLowerCase(Locale.ROOT)))covers.add(p.media.get(0));
        for(XSource.Post p:posts)if(!p.media.isEmpty()&&covers.size()<4)covers.add(p.media.get(0));
        Set<String> resources=new LinkedHashSet<>();
        for(XSource.Post p:posts)if(!p.avatar().isEmpty())resources.add(p.avatar());
        resources.addAll(covers);
        boolean changed=false;long start=SystemClock.elapsedRealtime();
        for(String key:resources){
            if(Thread.currentThread().isInterrupted()||SystemClock.elapsedRealtime()-start>9000)break;
            if(cached(c,key)==null&&load(c,key)!=null)changed=true;
        }
        return changed;
    }
}
