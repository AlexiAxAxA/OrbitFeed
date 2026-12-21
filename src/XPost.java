package io.github.alexiaxaxa.orbitfeed;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

public class XPost extends Activity {
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        try{
            Intent i=getIntent();int slot=i.getIntExtra("slot",-1);
            if(slot<1)return;
            Board.Tile tile=Board.read(this,slot).find(i.getStringExtra("key"));
            if(tile==null||!tile.type.equals("xfeed"))return;
            if(i.getBooleanExtra("refresh",false)){XJob.now(this,slot,tile.key);return;}
            String id=i.getStringExtra("post");
            for(XSource.Post p:XSource.decode(tile.path))if(p.id.equals(id)){
                startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(p.link())));return;
            }
            Toast.makeText(this,"Feed updated. Choose the post again.",Toast.LENGTH_SHORT).show();
        }catch(RuntimeException e){Toast.makeText(this,"Could not open post",Toast.LENGTH_SHORT).show();}
        finally{finish();}
    }
}
