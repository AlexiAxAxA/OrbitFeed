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
    final int slop,threshold,radius;
    float startX,startY,progress;
    boolean top,bottom,tracking,dragging;
    int direction;

    XPull(Studio a,View content,ListView list,String tileKey,Runnable action){
        super(a);
        posts=list;key=tileKey;reload=action;
        slop=ViewConfiguration.get(a).getScaledTouchSlop();threshold=a.dp(64);radius=a.dp(17);
        addView(content,new LayoutParams(-1,-1));
        setClickable(true);
    }
    void lockParent(boolean locked){
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(locked);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            startX=e.getX();startY=e.getY();progress=0;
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
        super.dispatchDraw(canvas);
        boolean busy=XFeed.loading.contains(key);
        if(!busy&&!dragging)return;
        float p=busy?1:Math.min(1,progress);
        int sign=busy?1:direction;
        float edge=posts.getVisibility()==VISIBLE?posts.getTop():findViewById(R.id.xempty).getTop();
        float base=sign>0?edge:getHeight()-getPaddingBottom();
        float cx=getWidth()/2f,cy=base+sign*radius*(2.5f*p-1);
        canvas.save();canvas.clipRect(0,edge,getWidth(),getHeight());
        paint.setStyle(Paint.Style.FILL);paint.setColor(p>=1?Studio.COLORS[0]:0xff30393f);
        canvas.drawCircle(cx,cy,radius,paint);
        paint.setColor(p>=1?Studio.BG:Studio.WHITE);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(radius*.13f);
        float r=radius*.5f;
        float start=busy?(android.os.SystemClock.uptimeMillis()%850)*360f/850:-90;
        canvas.drawArc(cx-r,cy-r,cx+r,cy+r,start,busy?250:330*p,false,paint);
        canvas.restore();
        if(busy)postInvalidateOnAnimation();
    }
}
