package io.github.alexiaxaxa.orbitfeed;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Studio extends Activity {
    static final int PANEL=0xff20282b,BG=0xff0d1215,WHITE=0xfff3faf9;
    static final int[] COLORS={0xff91e5c7};
    final boolean live=true;
    int slot; Board board; Board.Tile selected;
    LinearLayout page;
    int dp(int d){return Math.round(getResources().getDisplayMetrics().density*d);}
    GradientDrawable bg(int color){GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(dp(15));return b;}
    void toast(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    TextView caption(String text){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(14);v.setTextColor(0xffbfcccd);
        v.setPadding(0,dp(9),0,dp(9));return v;
    }
    TextView chip(String text,int color,View.OnClickListener click){
        TextView v=caption(text);v.setBackground(bg(color));v.setGravity(Gravity.CENTER);
        v.setTextColor(color==COLORS[0]?BG:WHITE);v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(dp(12),0,dp(12),0);v.setMinHeight(dp(46));v.setOnClickListener(click);return v;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        slot=state==null?getIntent().getIntExtra("slot",Board.prefs(this).getInt("active",1)):state.getInt("slot",1);
        if(slot<1||!Board.prefs(this).contains(slot+".key"))slot=Board.prefs(this).getInt("active",1);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
            i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        page=new LinearLayout(this);page.setOrientation(1);page.setPadding(dp(16),dp(16),dp(16),dp(26));
        scroll.addView(page);setContentView(scroll);
        board=Board.read(this,slot);
        XFeed.settings(this);
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        setIntent(intent);
        if(!intent.hasExtra("xsettings"))return;
        slot=intent.getIntExtra("slot",slot);
        board=Board.read(this,slot);
        XFeed.settings(this);
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("slot",slot);}
    @Override protected void onResume(){super.onResume();board=Board.read(this,slot);refresh();}
    boolean edited;
    @Override protected void onStop(){
        super.onStop();
        if(edited)BoardProvider.returnToFeed(getApplicationContext(),slot);
        edited=false;
    }
    void change(){
        edited=true;
        board.save(this,slot);Board.prefs(this).edit().putInt("active",slot).apply();
        refresh();BoardProvider.refresh(this,slot);
    }
    void feeds(){
        List<Integer> ids=new ArrayList<>();List<String> labels=new ArrayList<>();
        for(String k:Board.prefs(this).getAll().keySet())if(k.matches("[0-9]+[.]key"))ids.add(Integer.parseInt(k.split("[.]")[0]));
        Collections.sort(ids);
        for(int id:ids)labels.add(Board.read(this,id).tiles.get(0).target.replace(",",", "));
        labels.add("＋ New feed");
        new AlertDialog.Builder(this).setTitle("Your feeds").setItems(labels.toArray(new String[0]),(d,n)->{
            if(n==ids.size()){
                int next=ids.get(ids.size()-1)+1;
                XAuthors form=new XAuthors(this,null);
                form.newSlot=next;
            }else{
                slot=ids.get(n);board=Board.read(this,slot);Board.prefs(this).edit().putInt("active",slot).apply();refresh();
            }
        }).show();
    }
    void refresh(){
        page.removeAllViews();selected=board.tiles.isEmpty()?null:board.tiles.get(0);
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=caption("OrbitFeed");title.setTextSize(28);title.setTypeface(Typeface.DEFAULT_BOLD);title.setTextColor(COLORS[0]);
        bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(selected!=null)bar.addView(chip("Feeds  ▾",PANEL,v->feeds()));
        page.addView(bar);
        if(selected==null){
            TextView headline=caption("Follow public X accounts on your home screen.");
            headline.setTextColor(WHITE);headline.setTextSize(25);page.addView(headline);
            page.addView(caption("Choose up to six accounts. Add keywords to mark posts with a red outline, then pin your feed."));
            page.addView(chip("＋ Create a feed",COLORS[0],v->XFeed.configure(this,null)));
            page.addView(caption("Independent RSS reader. No X login required. Public accounts only."));
            return;
        }
        page.addView(caption("X   /   "+selected.target.replace(",", "   ·   ")));
        FrameLayout box=new FrameLayout(this);
        int height=Math.max(dp(310),Math.min(dp(620),(int)(getResources().getDisplayMetrics().heightPixels*.58)));
        page.addView(box,new LinearLayout.LayoutParams(-1,height));
        box.addView(XFeed.local(this,selected,box,0),new FrameLayout.LayoutParams(-1,-1));
        page.addView(caption(XFeed.status(selected)));
        page.addView(chip("Add to home screen",COLORS[0],v->pin()));
        page.addView(caption("Pull down on the newest post in the widget to reveal new."));
        page.addView(chip("Delete feed",PANEL,v->removeFeed()));
    }
    void removeFeed(){
        for(int id:BoardProvider.ids(this))if(Board.prefs(this).getInt("widget"+id,0)==slot){toast("Remove the home screen widget first.");return;}
        new AlertDialog.Builder(this).setMessage("Delete this feed and its saved posts?").setNegativeButton("Cancel",null)
            .setPositiveButton("Delete",(d,n)->{
                SharedPreferences p=Board.prefs(this);SharedPreferences.Editor edit=p.edit();
                int next=1;
                for(String k:p.getAll().keySet()){
                    if(k.startsWith(slot+"."))edit.remove(k);
                    else if(k.matches("[0-9]+[.]key"))next=Integer.parseInt(k.split("[.]")[0]);
                }
                slot=next;edit.putInt("active",slot).apply();board=Board.read(this,slot);refresh();
            }).show();
    }
    void pin(){
        Board.prefs(this).edit().putInt("active",slot).apply();
        AppWidgetManager manager=AppWidgetManager.getInstance(this);
        try{
            if(manager.isRequestPinAppWidgetSupported()&&manager.requestPinAppWidget(new ComponentName(this,BoardProvider.class),null,null))return;
        }catch(RuntimeException ignored){}
        new AlertDialog.Builder(this).setMessage("Long press the home screen, choose Widgets and drag OrbitFeed into place.").setPositiveButton("OK",null).show();
    }
}
