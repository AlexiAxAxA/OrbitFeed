package io.github.alexiaxaxa.orbitfeed;

import android.app.job.*;
import android.content.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;

public class XJob extends JobService {
    static final int PERIODIC=8267;
    static final ExecutorService queue=Executors.newSingleThreadExecutor();
    final Map<Integer,Future<?>> running=new HashMap<>();
    static class Target{
        int slot;Board.Tile tile;
        Target(int s,Board.Tile t){slot=s;tile=t;}
    }
    static Collection<Target> targets(Context c){
        Map<String,Target> unique=new LinkedHashMap<>();
        SharedPreferences p=Board.prefs(c);
        for(int id:BoardProvider.ids(c)){
            int slot=p.getInt("widget"+id,0);if(slot<=0)continue;
            String key=p.getString("only"+id,"");
            for(Board.Tile t:Board.read(c,slot).tiles)if(t.type.equals("xfeed")&&(key.isEmpty()||t.key.equals(key)))
                unique.put(t.key,new Target(slot,t));
        }
        return unique.values();
    }
    static int minutes(Collection<Target> targets){
        int min=0;
        for(Target item:targets){
            int m=item.tile.interval;
            if(m>0&&(min==0||m<min))min=m;
        }
        return min;
    }
    static void schedule(Context c){
        int minutes=minutes(targets(c));JobScheduler system=c.getSystemService(JobScheduler.class);
        JobInfo previous=system.getPendingJob(PERIODIC);
        if(minutes==0){if(previous!=null)system.cancel(PERIODIC);return;}
        long ms=minutes*60000L;
        if(previous!=null&&previous.getIntervalMillis()==ms)return;
        system.schedule(new JobInfo.Builder(PERIODIC,new ComponentName(c,XJob.class))
            .setPeriodic(ms).setPersisted(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setRequiresBatteryNotLow(true).setBackoffCriteria(900000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build());
    }
    static boolean now(Context c,int slot,String key){
        PersistableBundle bundle=new PersistableBundle();bundle.putString("key",key);bundle.putInt("slot",slot);
        JobScheduler system=c.getSystemService(JobScheduler.class);
        int id=10000+(key.hashCode()&0x3fffffff);
        if(system.getPendingJob(id)!=null)return false;
        return system.schedule(new JobInfo.Builder(id,new ComponentName(c,XJob.class)).setExtras(bundle)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(0).setOverrideDeadline(1000).build())==JobScheduler.RESULT_SUCCESS;
    }
    @Override public boolean onStartJob(JobParameters args){
        int job=args.getJobId();
        int slot=args.getExtras().getInt("slot",0);
        Future<?> f=queue.submit(()->{
            boolean notified=false;
            try{
                long now=System.currentTimeMillis();
                for(Target target:targets(this)){
                    Board.Tile t=target.tile;
                    if(Thread.currentThread().isInterrupted())return;
                    if(job==PERIODIC){
                        if(t.interval<=0||now>=t.checked&&now-t.checked<t.interval*60000L-300000L)continue;
                    }else if(!t.key.equals(args.getExtras().getString("key"))||target.slot!=args.getExtras().getInt("slot"))continue;
                    XSource.update(getApplicationContext(),target.slot,t,job!=PERIODIC);
                    if(job!=PERIODIC){BoardProvider.finished(getApplicationContext(),slot);notified=true;}
                    Board.Tile current=Board.read(this,target.slot).find(t.key);
                    if(current!=null&&current.type.equals("xfeed")&&XMedia.warm(this,current))
                        BoardProvider.refresh(this,target.slot);
                }
            }finally{
                if(job!=PERIODIC&&!notified)BoardProvider.finished(getApplicationContext(),slot);
                if(!Thread.currentThread().isInterrupted())getMainExecutor().execute(()->{
                    if(running.remove(job)!=null)jobFinished(args,false);
                });
            }
        });
        running.put(job,f);return true;
    }
    @Override public boolean onStopJob(JobParameters args){
        if(args.getJobId()!=PERIODIC)BoardProvider.finished(getApplicationContext(),args.getExtras().getInt("slot",0));
        Future<?> f=running.remove(args.getJobId());if(f!=null)f.cancel(true);return false;
    }
}
