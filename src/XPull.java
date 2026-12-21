package io.github.alexiaxaxa.orbitfeed;

import android.graphics.*;
import android.view.*;
import android.widget.*;

// OrbitFeed can observe the entire drag here, including when a child owns horizontal swipes.
// On the launcher the same feed layout is inflated as plain RemoteViews.
final class XPull extends FrameLayout {
    final ListView posts;
    final Runnable reload;
    final String key;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final NewLoader loader=new NewLoader();
    final View body;
    long started,fullyOpen=-1;
    static final long HOLD=2000;
    static boolean ready(long opened,long now){return opened>=0&&now-opened>=HOLD;}
    final int slop,threshold,radius;
    float startX,startY,progress;
    boolean tracking,dragging;

    XPull(Studio a,View content,ListView list,String tileKey,Runnable action){
        super(a);
        posts=list;key=tileKey;reload=action;
        slop=ViewConfiguration.get(a).getScaledTouchSlop();threshold=a.dp(64);radius=a.dp(17);
        body=list.getVisibility()==VISIBLE?content.findViewById(R.id.lists):content.findViewById(R.id.xempty);
        started=android.os.SystemClock.uptimeMillis();
        addView(content,new LayoutParams(-1,-1));
        setClickable(true);
    }
    void lockParent(boolean locked){
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(locked);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            started=android.os.SystemClock.uptimeMillis();startX=e.getX();startY=e.getY();progress=0;
            dragging=false;fullyOpen=-1;
            tracking=!posts.canScrollVertically(-1)&&!XFeed.loading.contains(key);
            boolean handled=super.dispatchTouchEvent(e);
            if(tracking)lockParent(true);
            return handled;
        }
        if(action==MotionEvent.ACTION_POINTER_DOWN)tracking=false;
        float dy=e.getY()-startY;
        if(action==MotionEvent.ACTION_MOVE&&tracking){
            float dx=Math.abs(e.getX()-startX);
            if(!dragging&&Math.max(dx,Math.abs(dy))>slop){
                if(Math.abs(dy)<=dx||dy<=0){
                    tracking=false;
                }else{
                    MotionEvent cancel=MotionEvent.obtain(e);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);cancel.recycle();
                    lockParent(true);dragging=true;
                }
            }
            if(dragging){
                progress=Math.max(0,dy/threshold);
                if(progress<1)fullyOpen=-1;
                else if(fullyOpen<0)fullyOpen=e.getEventTime();
                invalidate();
            }
        }
        boolean end=action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP;
        if(dragging){
            if(end){
                boolean fire=tracking&&action==MotionEvent.ACTION_UP&&dy>=threshold&&ready(fullyOpen,e.getEventTime());
                tracking=dragging=false;progress=0;lockParent(false);invalidate();
                if(fire){
                    android.util.Log.i("OrbitFeed","Pull released");
                    reload.run();
                }
            }
            return true;
        }
        if(end){tracking=false;lockParent(false);}
        return super.dispatchTouchEvent(e);
    }
    @Override protected void dispatchDraw(Canvas canvas){
        boolean busy=XFeed.loading.contains(key);
        float p=busy?1:dragging?Math.min(1,progress):0;
        float offset=threshold*p;
        body.setTranslationY(offset);
        super.dispatchDraw(canvas);
        if(p<=0)return;
        float y=body.getTop();
        canvas.save();
        canvas.clipRect(body.getLeft(),y,body.getRight(),y+offset);
        paint.setColor(0xff171c24);
        canvas.drawRoundRect(body.getLeft(),y,body.getRight(),y+offset,radius,radius,paint);
        boolean animate=android.animation.ValueAnimator.areAnimatorsEnabled();
        loader.draw(canvas,getWidth()/2f,y+offset*(busy?.5f:.37f),Math.min(offset*.52f,radius*2f),
            android.os.SystemClock.uptimeMillis()-started,animate);
        if(!busy&&p>=1){
            long now=android.os.SystemClock.uptimeMillis();
            paint.setTextSize(radius*.68f);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(0xff91e5c7);
            canvas.drawText(ready(fullyOpen,now)?"Release to refresh":"Hold for 2 seconds",
                getWidth()/2f,y+offset*.9f,paint);
            if(!animate&&!ready(fullyOpen,now))postInvalidateDelayed(Math.max(1,HOLD-(now-fullyOpen)));
        }
        canvas.restore();
        if(animate)postInvalidateDelayed(33);
    }
}
