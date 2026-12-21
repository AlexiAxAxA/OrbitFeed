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
    long started;
    final int slop,threshold,radius;
    float startX,startY,progress;
    boolean top,bottom,tracking,dragging;
    int direction;

    XPull(Studio a,View content,ListView list,String tileKey,Runnable action){
        super(a);
        posts=list;key=tileKey;reload=action;
        slop=ViewConfiguration.get(a).getScaledTouchSlop();threshold=a.dp(64);radius=a.dp(17);
        body=list.getVisibility()==VISIBLE?list:content.findViewById(R.id.xempty);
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
            top=!posts.canScrollVertically(-1);
            bottom=posts.getCount()>0&&!posts.canScrollVertically(1);
            dragging=false;
            tracking=(top||bottom)&&!XFeed.loading.contains(key);
            boolean handled=super.dispatchTouchEvent(e);
            if(tracking)lockParent(true);
            return handled;
        }
        if(action==MotionEvent.ACTION_POINTER_DOWN)tracking=false;
        float dy=e.getY()-startY;
        if(action==MotionEvent.ACTION_MOVE&&tracking){
            float dx=Math.abs(e.getX()-startX);
            if(!dragging&&Math.max(dx,Math.abs(dy))>slop){
                if(Math.abs(dy)<=dx||(dy>0?!top:!bottom)){
                    tracking=false;
                }else{
                    MotionEvent cancel=MotionEvent.obtain(e);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);cancel.recycle();
                    lockParent(true);direction=dy>0?1:-1;dragging=true;
                }
            }
            if(dragging){progress=Math.max(0,dy*direction/threshold);invalidate();}
        }
        boolean end=action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP;
        if(dragging){
            if(end){
                boolean fire=tracking&&action==MotionEvent.ACTION_UP&&dy*direction>=threshold;
                tracking=dragging=false;progress=0;lockParent(false);invalidate();
                if(fire)reload.run();
            }
            return true;
        }
        if(end){tracking=false;lockParent(false);}
        return super.dispatchTouchEvent(e);
    }
    @Override protected void dispatchDraw(Canvas canvas){
        boolean busy=XFeed.loading.contains(key);
        float p=busy?1:dragging?Math.min(1,progress):0;
        int sign=busy?1:direction;
        float offset=threshold*p;
        // Keep the list below the author rail when revealing the bottom loader.
        body.setClipBounds(sign<0&&offset>0?new Rect(0,(int)offset,body.getWidth(),body.getHeight()):null);
        body.setTranslationY(sign*offset);
        super.dispatchDraw(canvas);
        if(p<=0)return;
        float top=body.getTop(),bottom=body.getBottom();
        float y=sign>0?top:bottom-offset;
        canvas.save();
        canvas.clipRect(body.getLeft(),y,body.getRight(),y+offset);
        paint.setColor(0xff171c24);
        canvas.drawRoundRect(body.getLeft(),y,body.getRight(),y+offset,radius,radius,paint);
        boolean animate=android.animation.ValueAnimator.areAnimatorsEnabled();
        loader.draw(canvas,getWidth()/2f,y+offset/2,Math.min(offset*.7f,radius*2.15f),
            android.os.SystemClock.uptimeMillis()-started,animate);
        canvas.restore();
        if(animate)postInvalidateDelayed(33);
    }
}
