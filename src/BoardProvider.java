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
            // A fresh bottom-stacked list can position the newest post above the fold,
            // leaving the pull row just outside the viewport after each refresh.
            view=new RemoteViews(c.getPackageName(),R.layout.widget_shell);
            view.removeAllViews(R.id.shell);
            view.addView(R.id.shell,XFeed.widget(c,b.tiles.get(0),id,slot,w));
        }
        Board.prefs(c).edit().putLong("draw"+id,System.currentTimeMillis()).apply();
        manager.updateAppWidget(id,view);
        if(Build.VERSION.SDK_INT<31)manager.notifyAppWidgetViewDataChanged(id,R.id.xlist);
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
                        p.edit().remove("menu"+id).apply();
                        if(region==XFeed.RELOAD)XJob.now(c,slot,t.key);
                        else{XFeed.choose(c,slot,t.key,region);refresh(c,slot);}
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
            c.revokeUriPermission(EdgeArt.uri(id),Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Board.prefs(c).edit().remove("menu"+id).remove("draw"+id).remove("widget"+id).apply();
        }
        XJob.schedule(c);
    }
}
