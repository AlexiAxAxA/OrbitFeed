package io.github.alexiaxaxa.orbitfeed;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import static android.util.TypedValue.COMPLEX_UNIT_DIP;

final class XFeed {
    static final int ALL=0, PREV=20, NEXT=21, RELOAD=12, MENU=22;
    static final int[] PERIODS={0,30,60,120,360};
    static final String[] LABELS={"Manual only","Every 30 minutes","Every hour","Every 2 hours","Every 6 hours"};
    static final Set<String> loading=Collections.synchronizedSet(new HashSet<>());
    static String status(Board.Tile t){
        if(loading.contains(t.key))return "Loading posts…";
        String hint="Pull down on the newest post, hold for 2 seconds, then release.";
        return t.unit.isEmpty()?hint:t.unit+"\n"+hint;
    }
    static void configure(Studio a,Board.Tile old){new XAuthors(a,old);}
    static void request(Context c,int slot,Board.Tile t,Runnable complete){
        if(complete==null){XJob.now(c,slot,t.key);return;}
        Context app=c.getApplicationContext();
        if(!loading.add(t.key))return;
        XJob.queue.execute(()->{
            try{XSource.update(app,slot,t,true);}
            finally{loading.remove(t.key);app.getMainExecutor().execute(complete);}
            for(XJob.Target pinned:XJob.targets(app))if(pinned.slot==slot&&pinned.tile.key.equals(t.key)){
                if(XMedia.warm(app,pinned.tile))BoardProvider.refresh(app,slot);
                break;
            }
        });
    }
    static void reload(Studio a,Board.Tile t){
        int slot=a.slot;
        if(loading.contains(t.key)){a.toast("Already refreshing");return;}
        request(a,slot,t,()->{
            if(a.isDestroyed()||a.isFinishing()||a.slot!=slot)return;
            a.board=Board.read(a,slot);a.selected=a.board.find(t.key);a.refresh();
            if(a.selected!=null&&!a.selected.unit.isEmpty())a.toast(a.selected.unit);
        });a.refresh();
    }
    static List<XSource.Post> filtered(Board.Tile t){
        String[] people=t.target.split(",");List<XSource.Post> out=XSource.decode(t.path);
        if(t.count>0&&t.count<=people.length)out.removeIf(post->!people[t.count-1].equalsIgnoreCase(post.name));
        out.sort(XSource.NEWEST);return out;
    }
    static void select(Board.Tile t,int action){
        int n=t.target.split(",").length;
        if(action==NEXT)t.count=t.count>=n?1:t.count+1;
        else if(action==PREV)t.count=t.count<=1?n:t.count-1;
        else if(action>=0&&action<=n)t.count=action;
    }
    static void choose(Context c,int slot,String key,int action){
        synchronized(Board.class){
            Board b=Board.read(c,slot);Board.Tile t=b.find(key);if(t==null||!t.type.equals("xfeed"))return;
            select(t,action);b.save(c,slot);
        }
    }
    static String date(XSource.Post p){
        return Instant.ofEpochMilli(p.time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM  HH:mm"))+"  ↗";
    }
    static String empty(Board.Tile t){
        if(loading.contains(t.key))return "Loading posts…";
        return t.unit.isEmpty()?"No posts yet":t.unit;
    }
    static String stamp(Board.Tile t){
        if(loading.contains(t.key))return "…";
        if(t.stamp.isEmpty())return t.unit.isEmpty()?"—":"Error";
        return t.stamp.replace(" ","\n");
    }
    static RemoteViews widget(Context c,Board.Tile t,int id,int slot,int width){
        String pkg=c.getPackageName();
        int listId=R.id.xlist;
        // Reinflate so a new feed always starts with its newest post.
        boolean alternate=Board.prefs(c).getBoolean("alt"+id,false);
        Board.prefs(c).edit().putBoolean("alt"+id,!alternate).apply();
        RemoteViews rv=new RemoteViews(pkg,alternate?R.layout.xfeed_alt:R.layout.xfeed);
        String[] people=t.target.split(",");
        XColors colors=new XColors(t);
        boolean all=t.count<=0||t.count>people.length;
        List<XSource.Post> posts=filtered(t);
        boolean single=people.length==1;
        rv.setViewVisibility(R.id.xall,single?View.GONE:View.VISIBLE);
        boolean menu=!single&&Board.prefs(c).getBoolean("menu"+id,false);
        String current=all&&people.length>1?"Accounts":XProfile.label(posts,people[all?0:t.count-1]);
        rv.setTextViewText(R.id.xcurrent,single?current:current+(menu?" ▴":" ▾"));
        rv.setTextViewText(R.id.xupdated,stamp(t));
        rv.setTextColor(R.id.xupdated,t.unit.isEmpty()?0xffd9dcdf:0xffff8c95);
        rv.setInt(R.id.xall,"setBackgroundResource",all?R.drawable.xactive:R.drawable.xbutton);
        rv.setTextColor(R.id.xall,all?Studio.BG:Studio.WHITE);
        rv.setTextColor(R.id.xcurrent,all?0xff94ffce:colors.get(people[t.count-1]));
        if(width<290&&android.os.Build.VERSION.SDK_INT>=31){
            rv.setViewLayoutWidth(R.id.xall,49,COMPLEX_UNIT_DIP);
            rv.setViewLayoutWidth(R.id.xadd,34,COMPLEX_UNIT_DIP);
        }
        for(int arrow:new int[]{R.id.xprev,R.id.xnext})
            rv.setViewVisibility(arrow,people.length==1||width<314?View.GONE:View.VISIBLE);
        rv.setViewVisibility(R.id.lists,posts.isEmpty()?View.GONE:View.VISIBLE);
        rv.setViewVisibility(R.id.xempty,!menu&&posts.isEmpty()?View.VISIBLE:View.GONE);
        rv.setTextViewText(R.id.xempty,empty(t)+" · Tap to retry");
        rv.setViewVisibility(R.id.xmenu,menu?View.VISIBLE:View.GONE);
        if(menu)showMenu(c,t,rv,id,people,colors);
        if(id>=0)bindActions(c,t,rv,id,slot);
        if(!posts.isEmpty()){
            Intent open=new Intent(c,XPost.class).setData(Uri.parse("orbitfeed://posts/"+id+"/"+t.key))
                .putExtra("slot",slot).putExtra("key",t.key);
            PendingIntent openPost=PendingIntent.getActivity(c,id,open,
                PendingIntent.FLAG_UPDATE_CURRENT|(android.os.Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
            rv.setPendingIntentTemplate(listId,openPost);
            boolean enablePull=!menu&&posts.size()>=4&&EdgeArt.prepare(c,id);
            if(enablePull){
                rv.setViewVisibility(R.id.xpullList,View.INVISIBLE);
                rv.setPendingIntentTemplate(R.id.xpullList,openPost);
            }
            if(android.os.Build.VERSION.SDK_INT>=31){
                List<RemoteViews> plain=rows(c,t,posts);
                Modern.bind(rv,listId,plain,1);
                if(enablePull)Modern.bind(rv,R.id.xpullList,pullRows(c,t,posts,id,plain),4);
            }else{
                Intent data=new Intent(c,LegacyRows.class).setData(Uri.parse("orbitfeed://list/"+id+"/"+slot)).putExtra("slot",slot);
                rv.setRemoteAdapter(listId,data);
                if(enablePull){
                    Intent pull=new Intent(data).setData(Uri.parse("orbitfeed://pull/"+id+"/"+slot+"/"+Board.prefs(c).getLong("token"+id,0)))
                        .putExtra("pullId",id);
                    rv.setRemoteAdapter(R.id.xpullList,pull);
                }
            }
            rv.setScrollPosition(listId,0);
        }
        return rv;
    }
    static class Modern {
        static void bind(RemoteViews rv,int list,List<RemoteViews> data,int types){
            RemoteViews.RemoteCollectionItems.Builder builder=new RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(types);
            for(int i=0;i<data.size();i++)builder.addItem(i,data.get(i));
            rv.setRemoteAdapter(list,builder.build());
        }
    }
    static List<RemoteViews> pullRows(Context c,Board.Tile t,List<XSource.Post> posts,int id,List<RemoteViews> plain){
        List<RemoteViews> pull=new ArrayList<>(plain);
        String pkg=c.getPackageName();
        RemoteViews first=rows(c,t,posts.subList(0,1)).get(0);
        EdgeArt.bind(c,id,first,R.id.xready,"ready");
        pull.set(0,first);
        RemoteViews begin=new RemoteViews(pkg,R.layout.xpull);
        RemoteViews finish=new RemoteViews(pkg,R.layout.xfinish);
        EdgeArt.bind(c,id,begin,R.id.xmark,"start");
        EdgeArt.bind(c,id,finish,R.id.xmark,"finish");
        pull.add(0,new RemoteViews(pkg,R.layout.xgap));
        pull.add(0,begin);
        pull.add(0,finish);
        return pull;
    }
    static List<RemoteViews> rows(Context c,Board.Tile t,List<XSource.Post> posts){
            List<RemoteViews> result=new ArrayList<>();
            String pkg=c.getPackageName();
            int[] covers={6};
            XColors colors=new XColors(t);
            XRules rules=new XRules(t);
            XProfile.Icons icons=new XProfile.Icons();
            for(XSource.Post p:posts){
                RemoteViews row=new RemoteViews(pkg,R.layout.xpost);
                row.setImageViewBitmap(R.id.xavatar,icons.remote(c,p,colors.get(p.name)));
                row.setTextViewText(R.id.xauthor,p.label());row.setTextViewText(R.id.xdate,date(p));
                row.setTextViewText(R.id.xbody,p.text);
                row.setInt(R.id.xcard,"setBackgroundResource",rules.matches(p)?R.drawable.xalert:R.drawable.xcard);
                XGallery.remote(c,row,p,covers);
                row.setTextColor(R.id.xauthor,colors.get(p.name));
                row.setInt(R.id.xstripe,"setBackgroundColor",colors.get(p.name));
                row.setOnClickFillInIntent(R.id.xitem,new Intent().putExtra("post",p.id));
                result.add(row);
            }
            return result;
    }
    static void action(Context c,Board.Tile t,RemoteViews rv,int id,int v,int region,String label){
        Intent tap=new Intent(c,BoardProvider.class).setAction(BoardProvider.TAP).putExtra("id",id)
            .putExtra("key",t.key).putExtra("region",region);
        rv.setContentDescription(v,label);
        rv.setOnClickPendingIntent(v,PendingIntent.getBroadcast(c,Objects.hash(id,t.key,v),tap,BoardProvider.FLAGS));
    }
    static void showMenu(Context c,Board.Tile t,RemoteViews rv,int id,String[] people,XColors colors){
        int[] pairs={R.id.xpair0,R.id.xpair1,R.id.xpair2};
        int[] views={R.id.xpick0,R.id.xpick1,R.id.xpick2,R.id.xpick3,R.id.xpick4,R.id.xpick5};
        List<XSource.Post> profiles=XSource.decode(t.path);
        for(int i=0;i<pairs.length;i++)rv.setViewVisibility(pairs[i],2*i<people.length?View.VISIBLE:View.GONE);
        for(int i=0;i<views.length;i++){
            int v=views[i];
            rv.setViewVisibility(v,i<people.length?View.VISIBLE:View.GONE);
            if(i>=people.length)continue;
            String name=XProfile.label(profiles,people[i]);
            boolean selected=t.count==i+1;
            rv.setTextViewText(v,name);
            rv.setInt(v,"setBackgroundResource",selected?R.drawable.xactive:R.drawable.xbutton);
            rv.setTextColor(v,selected?Studio.BG:colors.get(people[i]));
            action(c,t,rv,id,v,i+1,"Show "+name);
        }
    }
    static void bindActions(Context c,Board.Tile t,RemoteViews rv,int id,int slot){
        action(c,t,rv,id,R.id.xall,ALL,"All accounts");
        action(c,t,rv,id,R.id.xprev,PREV,"Previous account");
        action(c,t,rv,id,R.id.xnext,NEXT,"Next account");
        if(t.target.contains(","))action(c,t,rv,id,R.id.xcurrent,MENU,"Choose account");
        action(c,t,rv,id,R.id.xempty,RELOAD,"Retry");
        Intent edit=new Intent(c,Studio.class).putExtra("slot",slot);
        edit.setAction(c.getPackageName()+".EDIT").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        edit.putExtra("xsettings",t.key);
        rv.setContentDescription(R.id.xadd,"Add author");
        rv.setOnClickPendingIntent(R.id.xadd,PendingIntent.getActivity(c,Objects.hash(id,t.key,R.id.xadd),edit,BoardProvider.FLAGS));
    }
    static void settings(Studio a){
        String key=a.getIntent().getStringExtra("xsettings");
        if(key==null)return;
        a.getIntent().removeExtra("xsettings");
        Board.Tile t=a.board.find(key);
        if(t!=null&&"xfeed".equals(t.type))configure(a,t);
    }
    static void open(Studio a,XSource.Post post){
        try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(post.link())));}
        catch(RuntimeException e){a.toast("Could not open link");}
    }
    static void bindRows(Studio a,ListView list,XColors colors,List<XSource.Post> posts,XRules rules){
        XGallery gallery=new XGallery();
        XProfile.Icons icons=new XProfile.Icons();
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return posts.size();}
            public Object getItem(int i){return posts.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View view,ViewGroup parent){
                if(view==null)view=a.getLayoutInflater().inflate(R.layout.xpost,parent,false);
                XSource.Post p=posts.get(i);
                icons.bind(a,view.findViewById(R.id.xavatar),p,colors.get(p.name));
                ((TextView)view.findViewById(R.id.xauthor)).setText(p.label());
                ((TextView)view.findViewById(R.id.xauthor)).setTextColor(colors.get(p.name));
                view.findViewById(R.id.xstripe).setBackgroundColor(colors.get(p.name));
                ((TextView)view.findViewById(R.id.xdate)).setText(date(p));
                ((TextView)view.findViewById(R.id.xbody)).setText(p.text);
                view.findViewById(R.id.xcard).setBackgroundResource(rules.matches(p)?R.drawable.xalert:R.drawable.xcard);
                gallery.bind(a,view,p);return view;
            }
        });
        list.setOnItemClickListener((parent,v,i,item)->open(a,posts.get(i)));
        list.setOnTouchListener((v,e)->{
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN)v.getParent().requestDisallowInterceptTouchEvent(list.canScrollVertically(-1)||list.canScrollVertically(1));
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)v.getParent().requestDisallowInterceptTouchEvent(false);
            return false;
        });
        list.setSelection(0);
    }
    static View local(Studio a,Board.Tile t,FrameLayout box,int width){
        View root=a.getLayoutInflater().inflate(R.layout.xfeed,box,false);
        ListView list=root.findViewById(R.id.xlist);
        XColors colors=new XColors(t);
        List<XSource.Post> posts=filtered(t);bindRows(a,list,colors,posts,new XRules(t));
        List<XSource.Post> profiles=t.count==0?posts:XSource.decode(t.path);
        TextView message=root.findViewById(R.id.xempty);
        message.setText(empty(t));message.setVisibility(posts.isEmpty()?View.VISIBLE:View.GONE);
        root.findViewById(R.id.lists).setVisibility(posts.isEmpty()?View.GONE:View.VISIBLE);
        TextView updated=root.findViewById(R.id.xupdated);
        updated.setText(stamp(t));
        if(!t.unit.isEmpty())updated.setTextColor(0xffff8c95);
        LinearLayout header=root.findViewById(R.id.xheader);
        header.removeView(root.findViewById(R.id.xprev));header.removeView(root.findViewById(R.id.xnext));header.removeView(root.findViewById(R.id.xcurrent));
        String[] people=t.target.split(",");
        java.util.function.IntConsumer pick=which->{
            if(!a.live)return;
            if(which==t.count){list.setSelection(0);return;}
            choose(a,a.slot,t.key,which);a.board=Board.read(a,a.slot);a.selected=a.board.find(t.key);
            BoardProvider.refresh(a,a.slot);a.refresh();
        };
        HorizontalScrollView rail=new HorizontalScrollView(a){
            float downX,downY;
            @Override public boolean dispatchTouchEvent(MotionEvent e){
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
                    downX=e.getX();downY=e.getY();getParent().requestDisallowInterceptTouchEvent(true);
                }
                if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){
                    getParent().requestDisallowInterceptTouchEvent(false);
                    float dx=e.getX()-downX;
                    if(e.getActionMasked()==MotionEvent.ACTION_UP&&Math.abs(dx)>a.dp(28)&&Math.abs(dx)>Math.abs(e.getY()-downY)
                        &&!canScrollHorizontally(1)&&!canScrollHorizontally(-1)){
                        MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);cancel.recycle();
                        pick.accept(dx<0?(t.count>=people.length?1:t.count+1):(t.count<=1?people.length:t.count-1));
                        return true;
                    }
                }
                return super.dispatchTouchEvent(e);
            }
        };
        rail.setHorizontalScrollBarEnabled(false);rail.setFillViewport(true);
        LinearLayout chips=new LinearLayout(a);rail.addView(chips,new FrameLayout.LayoutParams(-2,-1));
        header.addView(rail,1,new LinearLayout.LayoutParams(0,-1,1));
        rail.addOnLayoutChangeListener((v,l,top,r,b,ol,ot,or,ob)->{
            int available=r-l-a.dp(4);
            if(available<=0||r-l==or-ol)return;
            for(int i=0;i<chips.getChildCount();i++){
                TextView label=(TextView)chips.getChildAt(i);
                label.setMinWidth(Math.min(a.dp(88),available));
                label.setMaxWidth(Math.min(a.dp(155),available));
            }
            if(t.count>0&&t.count<=chips.getChildCount()){
                rail.post(()->rail.scrollTo(Math.max(0,chips.getChildAt(t.count-1).getLeft()-a.dp(2)),0));
            }
        });
        for(int n=0;n<=people.length;n++){
            int action=n;
            TextView chip;
            if(n==0){
                chip=root.findViewById(R.id.xall);
                if(people.length==1){chip.setVisibility(View.GONE);continue;}
                chip.setText("Accounts ▾");
                chip.getLayoutParams().width=a.dp(82);
            }
            else{
                chip=new TextView(a);chip.setText(XProfile.label(profiles,people[n-1]));
                chip.setSingleLine(true);chip.setEllipsize(android.text.TextUtils.TruncateAt.END);chip.setMaxWidth(a.dp(155));chip.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,13);
                chip.setTypeface(Typeface.create("sans-serif-medium",0));chip.setGravity(Gravity.CENTER);
                chip.setPadding(a.dp(11),0,a.dp(11),0);chip.setSingleLine();chip.setMinWidth(a.dp(88));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-1,1);lp.setMargins(a.dp(2),0,a.dp(2),0);
                chips.addView(chip,lp);

            }
            int accent=n==0?Studio.COLORS[0]:colors.get(people[n-1]);
            if(n==t.count)chip.setBackground(a.bg(accent));else chip.setBackgroundResource(R.drawable.xbutton);
            chip.setTextColor(n==t.count?Studio.BG:n==0?Studio.WHITE:accent);
            if(n==0)chip.setOnClickListener(v->Accounts.dialog(a,t,pick).show());
            else chip.setOnClickListener(v->pick.accept(action));
        }
        if(!a.live)return root;
        root.findViewById(R.id.xadd).setOnClickListener(v->configure(a,t));
        updated.setContentDescription((t.stamp.isEmpty()?"":"Updated "+t.stamp+". ")+"Refresh feed");
        updated.setOnClickListener(v->reload(a,t));
        return new XPull(a,root,list,t.key,()->reload(a,t));
    }
}
