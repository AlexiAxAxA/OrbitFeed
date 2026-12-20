package io.github.alexiaxaxa.orbitfeed;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.*;
import android.widget.*;
import java.util.*;
import static android.util.TypedValue.COMPLEX_UNIT_DIP;

final class XGallery {
    final Map<String,Integer> positions=new HashMap<>();
    static String count(XSource.Post p,int n){return p.media.size()>1?(n+1)+" / "+p.media.size():"";}
    static String fallback(XSource.Post p,int n){
        String label=XMedia.video(p.media.get(n))?"▶ Video":"Photo";
        return label+(p.media.size()>1?"  "+count(p,n):"")+"  ↗";
    }
    static void remote(Context c,RemoteViews row,XSource.Post p,int[] remaining){
        boolean has=!p.media.isEmpty();
        row.setViewVisibility(R.id.xmedia,has?View.VISIBLE:View.GONE);
        if(!has)return;
        String key=p.media.get(0);
        Bitmap b=remaining[0]>0?XMedia.cached(c,key):null;
        if(b!=null){
            remaining[0]--;
            float scale=Math.min(1f,Math.min(360f/b.getWidth(),240f/b.getHeight()));
            b=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(scale*b.getWidth())),Math.max(1,Math.round(scale*b.getHeight())),true);
        }
        if(android.os.Build.VERSION.SDK_INT>=31)row.setViewLayoutHeight(R.id.xmedia,b==null?36:132,COMPLEX_UNIT_DIP);
        row.setImageViewBitmap(R.id.ximage,b);
        row.setViewVisibility(R.id.xplay,b!=null&&XMedia.video(key)?View.VISIBLE:View.GONE);
        row.setViewVisibility(R.id.xnumber,b==null||p.media.size()>1?View.VISIBLE:View.GONE);
        row.setTextViewText(R.id.xnumber,b==null?fallback(p,0):count(p,0));
    }
    void bind(Studio a,View row,XSource.Post p){
        View frame=row.findViewById(R.id.xmedia);
        frame.setVisibility(p.media.isEmpty()?View.GONE:View.VISIBLE);
        frame.setOnTouchListener(null);frame.setOnClickListener(null);frame.setClickable(false);
        ImageView image=frame.findViewById(R.id.ximage);
        image.setTag(null);image.setImageDrawable(null);
        if(p.media.isEmpty())return;
        show(a,frame,p,positions.getOrDefault(p.id,0));
        if(!a.live||p.media.size()<2)return;
        frame.setOnClickListener(v->XFeed.open(a,p));
        frame.setOnTouchListener(new View.OnTouchListener(){
            float x,y;boolean horizontal;
            public boolean onTouch(View v,MotionEvent event){
                float dx=event.getX()-x,dy=event.getY()-y;
                switch(event.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        x=event.getX();y=event.getY();horizontal=false;
                        // The ListView may still intercept a vertical drag.
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if(!horizontal&&Math.max(Math.abs(dx),Math.abs(dy))>a.dp(6)){
                            if(Math.abs(dx)>Math.abs(dy))horizontal=true;
                            else{
                                v.getParent().requestDisallowInterceptTouchEvent(false);
                                ViewParent up=v.getParent();
                                while(up!=null&&!(up instanceof ListView))up=up.getParent();
                                if(up!=null)up.getParent().requestDisallowInterceptTouchEvent(true);
                            }
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                        v.getParent().requestDisallowInterceptTouchEvent(false);
                        if(Math.abs(dx)>a.dp(24)&&Math.abs(dx)>Math.abs(dy)){
                            int i=positions.getOrDefault(p.id,0);
                            i=Math.max(0,Math.min(p.media.size()-1,i+(dx<0?1:-1)));
                            positions.put(p.id,i);show(a,v,p,i);
                        }else if(!horizontal&&Math.max(Math.abs(dx),Math.abs(dy))<a.dp(8))v.performClick();
                        break;
                    case MotionEvent.ACTION_CANCEL:v.getParent().requestDisallowInterceptTouchEvent(false);break;
                }
                return true;
            }
        });
    }
    void show(Studio a,View frame,XSource.Post p,int n){
        String key=p.media.get(n);
        ImageView image=frame.findViewById(R.id.ximage);
        image.setTag(key);
        Bitmap cached=XMedia.memory.get(key);
        display(frame,p,n,cached,cached==null&&a.live);
        if(cached!=null||!a.live)return;
        Context app=a.getApplicationContext();
        image.post(()->{
            if(!image.isAttachedToWindow()||!key.equals(image.getTag()))return;
            XMedia.queue.execute(()->{
                Bitmap bitmap=XMedia.load(app,key);
                app.getMainExecutor().execute(()->{
                    if(!a.isDestroyed()&&key.equals(image.getTag()))display(frame,p,n,bitmap,false);
                });
            });
        });
    }
    static void display(View frame,XSource.Post p,int n,Bitmap b,boolean loading){
        ImageView image=frame.findViewById(R.id.ximage);
        image.setImageBitmap(b);
        boolean video=XMedia.video(p.media.get(n));
        frame.findViewById(R.id.xplay).setVisibility(video&&b!=null?View.VISIBLE:View.GONE);
        TextView badge=frame.findViewById(R.id.xnumber);
        badge.setText(loading?"Loading…":b==null?fallback(p,n):count(p,n));
        badge.setVisibility(badge.length()==0?View.GONE:View.VISIBLE);
        frame.setContentDescription(loading?"Loading preview":(b==null?"Open in X":video?"Video":"Photo")+" "+count(p,n));
    }
}
