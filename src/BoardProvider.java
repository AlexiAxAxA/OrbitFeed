package io.github.alexiaxaxa.orbitfeed;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import java.util.concurrent.*;

public class BoardProvider extends AppWidgetProvider {
    static final int FLAGS=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
    static final String TAP="io.github.alexiaxaxa.orbitfeed.TAP";
    static final ExecutorService queue=Executors.newSingleThreadExecutor();
    // Accessed on queue only. A single tap covers all widgets sharing the same feed.
    private static final java.util.Map<Integer,Long> pending=new java.util.HashMap<>();
    private static final Handler ui=new Handler(Looper.getMainLooper());
    static boolean busy(int slot){return pending.containsKey(slot);}
    private static void banner(Context c,int slot,boolean show){
        SharedPreferences p=Board.prefs(c);
        for(int id:ids(c)){
            if(p.getInt("widget"+id,0)!=slot)continue;
            int layout=p.getBoolean("alt"+id,false)?R.layout.xfeed:R.layout.xfeed_alt;
            RemoteViews v=new RemoteViews(c.getPackageName(),layout);
            if(show&&p.getBoolean("menu"+id,false)){
                p.edit().remove("menu"+id).apply();
                render(c,id,slot);
                continue;
            }
            v.setViewVisibility(R.id.xloading,show?android.view.View.VISIBLE:android.view.View.GONE);
            AppWidgetManager.getInstance(c).partiallyUpdateAppWidget(id,v);
        }
    }
    private static void clear(Context c,int slot,Long token){
        if(pending.remove(slot,token)){
            banner(c,slot,false);
            android.util.Log.i("OrbitFeed","Button refresh finished");
        }
    }
    static void finished(Context c,int slot){
        queue.execute(()->{
            Long token=pending.get(slot);
            // JobScheduler can resume the job in a fresh process without the in-memory token.
            if(token==null){banner(c,slot,false);return;}
            long wait=Math.max(0,1000-(SystemClock.elapsedRealtime()-token));
            ui.postDelayed(()->queue.execute(()->clear(c,slot,token)),wait);
        });
    }
    private static void reload(Context context,int slot,Board.Tile tile){
        if(busy(slot))return;
        Context c=context.getApplicationContext();
        Long token=SystemClock.elapsedRealtime();
        pending.put(slot,token);
        // Stop showing progress even when the OS defers the network job.
        ui.postDelayed(()->queue.execute(()->clear(c,slot,token)),25000);
        banner(c,slot,true);
        android.util.Log.i("OrbitFeed","Button refresh requested");
        if(!XJob.now(c,slot,tile.key))finished(c,slot);
    }
    static int[] ids(Context c){return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c,BoardProvider.class));}
    static void refresh(Context context,int slot){
        Context c=context.getApplicationContext();
        queue.execute(()->{
            for(int id:ids(c))if(Board.prefs(c).getInt("widget"+id,0)==slot)render(c,id,slot);
            XJob.schedule(c);
        });
    }
    static void render(Context c,int id,int slot){
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        Board b=Board.read(c,slot);
        RemoteViews view;
        if(b.tiles.isEmpty()){
            view=new RemoteViews(c.getPackageName(),R.layout.start);
            view.setOnClickPendingIntent(R.id.start,PendingIntent.getActivity(c,id,new Intent(c,Studio.class),FLAGS));
        }else{
            int w=manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,260);
            view=XFeed.widget(c,b.tiles.get(0),id,slot,w);
        }
        manager.updateAppWidget(id,view);
        if(Build.VERSION.SDK_INT<31){
            manager.notifyAppWidgetViewDataChanged(id,R.id.xlist);
        }
    }
    @Override public void onReceive(Context c,Intent intent){
        String action=intent.getAction();
        if(AppWidgetManager.ACTION_APPWIDGET_DELETED.equals(action)){super.onReceive(c,intent);return;}
        boolean tap=TAP.equals(action),update=AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(action);
        if(!tap&&!update&&!AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED.equals(action)){super.onReceive(c,intent);return;}
        PendingResult result=goAsync();
        queue.execute(()->{
            try{
                SharedPreferences p=Board.prefs(c);
                int[] targets=update?intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS):
                    new int[]{intent.getIntExtra(tap?"id":AppWidgetManager.EXTRA_APPWIDGET_ID,-1)};
                if(targets==null)return;
                for(int id:targets){
                    if(id<=0)continue;
                    int slot=p.getInt("widget"+id,p.getInt("active",1));
                    if(tap){
                        Board.Tile t=Board.read(c,slot).find(intent.getStringExtra("key"));
                        if(t==null)continue;
                        int region=intent.getIntExtra("region",-1);
                        if(region==XFeed.MENU){
                            p.edit().putBoolean("menu"+id,!p.getBoolean("menu"+id,false)).apply();
                            render(c,id,slot);continue;
                        }
                        if(region==XFeed.RELOAD){
                            reload(c,slot,t);
                        }else{
                            p.edit().remove("menu"+id).apply();
                            XFeed.choose(c,slot,t.key,region);refresh(c,slot);
                        }
                    }else{
                        p.edit().putInt("widget"+id,slot).apply();
                        render(c,id,slot);
                    }
                }
                XJob.schedule(c);
            }finally{result.finish();}
        });
    }
    @Override public void onDeleted(Context c,int[] ids){
        for(int id:ids){
            Board.prefs(c).edit().remove("menu"+id).remove("alt"+id).remove("widget"+id).apply();
        }
        XJob.schedule(c);
    }
}
