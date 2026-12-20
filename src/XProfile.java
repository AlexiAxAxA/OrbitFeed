package io.github.alexiaxaxa.orbitfeed;

import android.content.Context;
import android.graphics.*;
import android.widget.ImageView;
import java.util.*;
import java.util.regex.*;

final class XProfile {
    private static final String CDN="https://pbs.twimg.com/";
    private static final Pattern PATH=Pattern.compile("profile_images/[0-9]{1,22}/[a-zA-Z0-9_-]{1,100}\\.(?:jpg|jpeg|png|webp)");
    final String display,avatar;

    XProfile(String title,String key){
        display=title.trim();
        avatar=valid(key)?key:"";
    }
    static boolean valid(String key){return PATH.matcher(key).matches();}
    static XProfile parse(String author,String title,String url){
        String tag="@"+author;
        title=title.trim();
        if(title.toLowerCase(Locale.ROOT).endsWith(tag.toLowerCase(Locale.ROOT)))
            title=title.substring(0,title.length()-tag.length()).replaceFirst("\\s*/\\s*$","").trim();
        if(title.isEmpty())title=author;
        if(title.length()>100)title=title.substring(0,100);
        String key=url.startsWith(CDN)?url.substring(CDN.length()).split("\\?",2)[0]:"";
        return new XProfile(title,key.replaceFirst("_(?:400x400|200x200|normal|mini)(?=\\.)","_bigger"));
    }
    static String label(List<XSource.Post> posts,String author){
        for(XSource.Post p:posts)if(p.name.equalsIgnoreCase(author))return p.label();
        return author;
    }

    static final class Icons {
        // One placeholder per author per feed. The ImageView clips the photo to its oval outline.
        private final Map<String,Bitmap> icons=new HashMap<>();
        Bitmap initial(XSource.Post post,int color){
            return icons.computeIfAbsent(post.name,name->{
                Bitmap b=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);
                b.eraseColor(color);
                Canvas canvas=new Canvas(b);Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
                pen.setColor(Studio.BG);pen.setTextSize(44);pen.setTextAlign(Paint.Align.CENTER);pen.setTypeface(Typeface.DEFAULT_BOLD);
                String label=post.label();
                canvas.drawText(label.substring(0,label.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT),40,40-(pen.ascent()+pen.descent())/2,pen);
                return b;
            });
        }
        Bitmap remote(Context c,XSource.Post post,int color){
            String key=post.avatar();
            if(key.isEmpty())return initial(post,color);
            Bitmap found=icons.get(post.name);
            if(found!=null)return found;
            Bitmap image=XMedia.cached(c,key);
            if(image==null)return initial(post,color);
            icons.put(post.name,image);
            return image;
        }
        void bind(Studio a,ImageView view,XSource.Post post,int color){
            String key=post.avatar();
            view.setTag(key);
            Bitmap photo=key.isEmpty()?null:XMedia.memory.get(key);
            view.setImageBitmap(photo==null?initial(post,color):photo);
            if(photo!=null||key.isEmpty()||!a.live)return;
            Context c=a.getApplicationContext();
            view.post(()->{
                if(!view.isAttachedToWindow()||!key.equals(view.getTag()))return;
                XMedia.queue.execute(()->{
                    Bitmap result=XMedia.load(c,key);
                    if(result!=null)c.getMainExecutor().execute(()->{
                        if(!a.isDestroyed()&&key.equals(view.getTag()))view.setImageBitmap(result);
                    });
                });
            });
        }
    }
}
