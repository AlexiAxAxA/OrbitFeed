package io.github.alexiaxaxa.orbitfeed;

import android.app.*;
import android.os.Bundle;
import java.util.*;
import java.util.function.IntConsumer;

public class Accounts extends Activity {
    static String[] labels(String[] people,List<XSource.Post> profiles){
        String[] result=new String[people.length+1];
        result[0]="All accounts";
        for(int i=0;i<people.length;i++){
            String label=XProfile.label(profiles,people[i]);
            result[i+1]=label.equalsIgnoreCase(people[i])?"@"+people[i]:label+"  ·  @"+people[i];
        }
        return result;
    }
    static AlertDialog dialog(Activity a,Board.Tile t,IntConsumer select){
        String[] items=labels(t.target.split(","),XSource.decode(t.path));
        return new AlertDialog.Builder(a).setTitle("Accounts")
            .setSingleChoiceItems(items,t.count,(d,i)->{d.dismiss();select.accept(i);}).create();
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        int slot=getIntent().getIntExtra("slot",-1);
        Board.Tile t=Board.read(this,slot).find(getIntent().getStringExtra("key"));
        if(t==null){finish();return;}
        AlertDialog picker=dialog(this,t,index->{
            XFeed.choose(this,slot,t.key,index);
            BoardProvider.refresh(this,slot);
        });
        picker.setOnDismissListener(d->finish());
        picker.show();
    }
}
