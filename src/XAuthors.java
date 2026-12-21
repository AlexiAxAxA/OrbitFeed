package io.github.alexiaxaxa.orbitfeed;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;

final class XAuthors {
    int newSlot;
    final Studio a;
    final String key;
    final XColors colors;
    final XRules rules;
    final List<String> names=new ArrayList<>();
    final LinearLayout list;
    final TextView label,add;
    final EditText input;
    final Spinner period;
    final AlertDialog dialog;
    XAuthors(Studio a, Board.Tile old){
        colors=new XColors(old);rules=new XRules(old);
        this.a=a;key=old==null?null:old.key;
        if(old!=null&&!old.target.isEmpty())Collections.addAll(names,old.target.split(","));
        LinearLayout form=new LinearLayout(a);form.setOrientation(1);form.setPadding(a.dp(18),a.dp(4),a.dp(18),a.dp(10));
        label=a.caption("");form.addView(label);
        LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
        input=new EditText(a);input.setHint("@handle or X profile URL");input.setSingleLine();
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);input.setTextSize(15);
        input.setOnEditorActionListener((v,action,e)->{
            if(action==EditorInfo.IME_ACTION_DONE||e!=null&&e.getKeyCode()==KeyEvent.KEYCODE_ENTER&&e.getAction()==KeyEvent.ACTION_DOWN){
                append();return true;
            }
            return false;
        });
        row.addView(input,new LinearLayout.LayoutParams(0,-2,1));
        add=a.chip("＋",Studio.COLORS[0],v->append());add.setTextSize(19);
        add.setPadding(0,0,0,0);add.setContentDescription("Add author");
        row.addView(add,new LinearLayout.LayoutParams(a.dp(44),a.dp(44)));form.addView(row);
        list=new LinearLayout(a);list.setOrientation(1);form.addView(list);
        form.addView(a.caption("Refresh when pinned"));
        period=new Spinner(a);period.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,XFeed.LABELS));
        int initial=2;
        if(old!=null)for(int j=0;j<XFeed.PERIODS.length;j++)if(XFeed.PERIODS[j]==old.interval)initial=j;
        period.setSelection(initial);form.addView(period,new LinearLayout.LayoutParams(-1,a.dp(46)));
        TextView info=a.caption("Public handles go to "+XSource.HOST[0]+", with fallback to "+XSource.HOST[1]+". Images load from pbs.twimg.com. Posts can be missing. Keywords stay on this device.");
        info.setTextSize(12);form.addView(info);
        ScrollView scroll=new ScrollView(a);scroll.addView(form);
        dialog=new AlertDialog.Builder(a).setTitle("X accounts").setView(scroll).setNegativeButton("Cancel",null)
            .setPositiveButton(old==null?"Load":"Save",null).create();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        render();dialog.show();
        dialog.getButton(-1).setOnClickListener(v->save());
    }
    void render(){
        label.setText("Selected "+names.size()+" of "+XSource.LIMIT);
        list.removeAllViews();
        for(String name:names){
            LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(a.bg(Studio.PANEL));
            TextView title=a.caption("@"+name);title.setPadding(a.dp(14),0,0,0);title.setTextColor(colors.get(name));
            title.setTypeface(Typeface.create("sans-serif-medium",0));
            row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            String words=rules.get(name);
            TextView alert=a.chip(words.isEmpty()?"Words":"Words ✓",words.isEmpty()?Studio.PANEL:0xff9d293d,v->edit(name));
            alert.setTextSize(13);alert.setContentDescription("Keywords for @"+name);
            row.addView(alert,new LinearLayout.LayoutParams(-2,a.dp(44)));
            TextView remove=a.chip("×",Studio.PANEL,v->{names.remove(name);rules.set(name,"");colors.remove(name);render();});
            remove.setTextSize(21);remove.setPadding(0,0,0,0);remove.setContentDescription("Remove @"+name);
            row.addView(remove,new LinearLayout.LayoutParams(a.dp(44),a.dp(44)));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=a.dp(6);list.addView(row,lp);
        }
        boolean available=names.size()<XSource.LIMIT;
        input.setEnabled(available);add.setEnabled(available);add.setAlpha(available?1f:.38f);
        input.setHint(available?"@handle or X profile URL":"Six accounts selected");
    }
    void edit(String name){
        LinearLayout form=new LinearLayout(a);form.setOrientation(1);form.setPadding(a.dp(22),a.dp(8),a.dp(22),0);
        form.addView(a.caption("A red outline marks any matching word or phrase. Separate entries with commas. Case is ignored."));
        EditText field=new EditText(a);field.setHint("new, reset, new model");
        field.setMaxLines(5);field.setTextSize(16);field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(400)});
        field.setText(rules.get(name));field.setSelection(field.length());form.addView(field);
        new AlertDialog.Builder(a).setTitle("Keywords for @"+name).setView(form)
            .setNegativeButton("Cancel",null).setNeutralButton("Clear",(d,i)->{rules.set(name,"");render();})
            .setPositiveButton("Done",(d,i)->{rules.set(name,field.getText().toString());render();}).show();
    }
    static String one(String raw,List<String> names){
        String s=raw.trim();
        if(s.isEmpty()||!s.matches("(?i)(?:@[a-z0-9_]{1,15}|[a-z0-9_]{1,15}|https?://(?:www\\.)?(?:x|twitter)\\.com/[a-z0-9_]{1,15}/?(?:[?#]\\S*)?)"))
            throw new IllegalArgumentException("Enter one handle or X profile URL");
        String name=XSource.names(s);
        for(String n:names)if(name.equalsIgnoreCase(n))throw new IllegalArgumentException("Already added");
        if(names.size()>=XSource.LIMIT)throw new IllegalArgumentException("Up to six accounts");
        return name;
    }
    boolean append(){
        try{
            names.add(one(input.getText().toString(),names));input.setError(null);input.setText("");render();
            if(input.isEnabled())input.requestFocus();
            return true;
        }catch(IllegalArgumentException ex){input.setError(ex.getMessage());input.requestFocus();return false;}
    }
    static void apply(Board.Tile t,List<String> names,int interval){
        t.triggers=new XRules(t).encode(names);
        t.authorColors=new XColors(t).encode(names);
        String clean=String.join(",",names);
        if(!clean.equals(t.target)){
            String[] before=t.target.split(",");
            String filter=t.count>0&&t.count<=before.length?before[t.count-1]:"";
            t.count=0;
            for(int j=0;j<names.size();j++)if(filter.equalsIgnoreCase(names.get(j)))t.count=j+1;
            t.path=XSource.merge(clean,t.path,Collections.emptyList());t.unit="";t.checked=0;
            if(XSource.decode(t.path).isEmpty())t.stamp="";
            t.target=clean;
        }
        t.interval=interval;
    }
    void save(){
        if(!input.getText().toString().trim().isEmpty()&&!append())return;
        if(names.isEmpty()){input.setError("Add an account");input.requestFocus();return;}
        if(key!=null&&XFeed.loading.contains(key)){a.toast("Wait for the refresh to finish");return;}
        if(key==null){
            if(newSlot>0){a.slot=newSlot;a.board=new Board();}
            a.selected=new Board.Tile();a.board.tiles.add(a.selected);
        }else{
            a.board=Board.read(a,a.slot);a.selected=a.board.find(key);
            if(a.selected==null||!a.selected.type.equals("xfeed")){dialog.dismiss();return;}
        }
        Board.Tile t=a.selected;
        boolean fetch=key==null||!t.target.equals(String.join(",",names))||t.stamp.isEmpty();
        apply(t,names,XFeed.PERIODS[period.getSelectedItemPosition()]);
        t.authorColors=colors.encode(names);t.triggers=rules.encode(names);
        dialog.dismiss();a.change();
        if(fetch)XFeed.reload(a,t);
    }
}
