package io.github.alexiaxaxa.orbitfeed;

import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import java.io.*;

// The host supplies row-binding hints, never finger events. Keep a plain newest-first
// list visible until the second list confirms it has reached the newest post.
public class EdgeArt extends ContentProvider {
    static final String AUTHORITY="io.github.alexiaxaxa.orbitfeed.art";
    static final Handler ui=new Handler(Looper.getMainLooper());
    static Uri root(int id){return Uri.parse("content://"+AUTHORITY+"/pull/"+id);}
    static Uri uri(int id,long token,String stage){return root(id).buildUpon().appendPath(Long.toString(token)).appendPath(stage).build();}
    static void reset(Context c,int id){
        SharedPreferences p=Board.prefs(c);
        if(p.contains("token"+id)){
            c.revokeUriPermission(root(id),Intent.FLAG_GRANT_READ_URI_PERMISSION);
            p.edit().remove("token"+id).remove("state"+id).remove("start"+id).apply();
        }
    }
    static boolean prepare(Context c,int id){
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo result=c.getPackageManager().resolveActivity(home,PackageManager.MATCH_DEFAULT_ONLY);
        if(result==null||result.activityInfo==null||"android".equals(result.activityInfo.packageName))return false;
        long token=SystemClock.elapsedRealtimeNanos();
        try{
            for(String stage:new String[]{"ready","start","finish"})
                c.grantUriPermission(result.activityInfo.packageName,uri(id,token,stage),Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }catch(SecurityException unavailable){return false;}
        Board.prefs(c).edit().putLong("token"+id,token).putString("state"+id,"waiting").apply();
        return true;
    }
    static void bind(Context c,int id,RemoteViews row,int view,String stage){
        row.setImageViewUri(view,uri(id,Board.prefs(c).getLong("token"+id,0),stage));
    }
    static void later(Context c,int id,long token,int delay,Runnable action){
        ui.postDelayed(()->BoardProvider.queue.execute(()->{
            if(Board.prefs(c).getLong("token"+id,0)==token)action.run();
        }),delay);
    }
    static void position(Context c,int id,int layout){
        SharedPreferences p=Board.prefs(c);
        long token=p.getLong("token"+id,0);
        if(token==0)return;
        later(c,id,token,Build.VERSION.SDK_INT<31?850:350,()->{
            if(!"waiting".equals(p.getString("state"+id,"")))return;
            p.edit().putString("state"+id,"positioning").apply();
            RemoteViews v=new RemoteViews(c.getPackageName(),layout);
            v.setScrollPosition(R.id.xpullList,3);
            android.appwidget.AppWidgetManager.getInstance(c).partiallyUpdateAppWidget(id,v);
        });
    }
    public boolean onCreate(){return true;}
    public String getType(Uri uri){return "image/png";}
    public Cursor query(Uri u,String[] p,String s,String[] a,String o){return null;}
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public ParcelFileDescriptor openFile(Uri path,String mode)throws FileNotFoundException{
        int id;long token;
        java.util.List<String> parts=path.getPathSegments();
        if(parts.size()!=4||!"r".equals(mode))throw new FileNotFoundException();
        try{id=Integer.parseInt(parts.get(1));token=Long.parseLong(parts.get(2));}
        catch(NumberFormatException e){throw new FileNotFoundException();}
        String stage=parts.get(3);
        if(id<=0||!path.equals(uri(id,token,stage)))throw new FileNotFoundException();
        Context c=getContext();
        long now=SystemClock.elapsedRealtime();
        BoardProvider.queue.execute(()->check(c,id,token,stage,now));
        return openPipeHelper(path,"image/png",null,id,(pipe,u,type,opts,widget)->{
            try(OutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(pipe)){
                Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG,100,out);
            }catch(IOException ignored){}
        });
    }
    static void check(Context c,int id,long token,String stage,long now){
        SharedPreferences p=Board.prefs(c);
        int slot=p.getInt("widget"+id,0);
        if(slot<=0||token<=0||token!=p.getLong("token"+id,0))return;
        String key="state"+id,state=p.getString(key,"");
        android.util.Log.i("OrbitFeed","Row "+stage+" in "+state);
        if("ready".equals(stage)){
            if(!"positioning".equals(state))return;
            p.edit().putString(key,"settling").apply();
            later(c,id,token,350,()->{
                if(!"settling".equals(p.getString(key,"")))return;
                int layout=p.getBoolean("alt"+id,false)?R.layout.xfeed:R.layout.xfeed_alt;
                RemoteViews v=new RemoteViews(c.getPackageName(),layout);
                v.setViewVisibility(R.id.xlist,android.view.View.GONE);
                v.setViewVisibility(R.id.xpullList,android.view.View.VISIBLE);
                p.edit().putString(key,"armed").apply();
                android.appwidget.AppWidgetManager.getInstance(c).partiallyUpdateAppWidget(id,v);
            });
            return;
        }
        if("waiting".equals(state)||"settling".equals(state)||"positioning".equals(state)){
            // A preloading launcher must keep the regular list and cannot initiate network work.
            p.edit().putString(key,"disabled").apply();
            return;
        }
        Runnable close=()->BoardProvider.render(c,id,slot);
        if("start".equals(stage)&&"armed".equals(state)){
            p.edit().putString(key,"pulling").putLong("start"+id,now).apply();
            later(c,id,token,7500,()->{if("pulling".equals(p.getString(key,"")))close.run();});
            return;
        }
        if(!"finish".equals(stage)||!"pulling".equals(state))return;
        p.edit().putString(key,"done").apply();
        long duration=now-p.getLong("start"+id,now);
        android.util.Log.i("OrbitFeed","Pull duration "+duration);
        if(duration<=10){
            // A host that batches both rows gives us no usable duration. Keep the
            // plain list instead of repeatedly rebuilding the same pull surface.
            android.util.Log.i("OrbitFeed","Batched rows: regular feed");
            int layout=p.getBoolean("alt"+id,false)?R.layout.xfeed:R.layout.xfeed_alt;
            RemoteViews v=new RemoteViews(c.getPackageName(),layout);
            v.setViewVisibility(R.id.xpullList,android.view.View.GONE);
            v.setViewVisibility(R.id.xlist,android.view.View.VISIBLE);
            p.edit().putString(key,"disabled").apply();
            android.appwidget.AppWidgetManager.getInstance(c).partiallyUpdateAppWidget(id,v);
            return;
        }
        long wall=System.currentTimeMillis();
        if(!PullTiming.accept(duration,wall-p.getLong("edge"+slot,0))||
                !c.getSystemService(PowerManager.class).isInteractive()){
            later(c,id,token,250,close);
            return;
        }
        Board b=Board.read(c,slot);
        if(b.tiles.isEmpty())return;
        p.edit().putLong("edge"+slot,wall).apply();
        android.util.Log.i("OrbitFeed","Slow pull requested a refresh");
        XJob.now(c,slot,b.tiles.get(0).key);
        // No network, job deferred, or no changed posts: never leave a spinner running.
        later(c,id,token,5000,close);
    }
}
