package io.github.alexiaxaxa.orbitfeed;

import android.content.*;
import android.widget.*;
import java.util.*;

public class LegacyRows extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent intent){
        int slot=intent.getIntExtra("slot",0);
        int id=intent.getIntExtra("pullId",-1);
        return new RemoteViewsFactory(){
            List<RemoteViews> rows=Collections.emptyList();
            public void onCreate(){}
            public void onDataSetChanged(){
                Board b=Board.read(LegacyRows.this,slot);
                if(b.tiles.isEmpty()){rows=Collections.emptyList();return;}
                Board.Tile t=b.tiles.get(0);
                List<XSource.Post> posts=XFeed.filtered(t);
                rows=XFeed.rows(LegacyRows.this,t,posts);
                if(id>0&&!posts.isEmpty())rows=XFeed.pullRows(LegacyRows.this,t,posts,id,rows);
            }
            public void onDestroy(){rows=Collections.emptyList();}
            public int getCount(){return rows.size();}
            public RemoteViews getViewAt(int n){return n>=0&&n<rows.size()?rows.get(n):null;}
            public RemoteViews getLoadingView(){
                // Supplying a measured placeholder prevents the host from binding row zero
                // just to estimate the height of every unloaded post.
                return id>0?new RemoteViews(getPackageName(),R.layout.xpending):null;
            }
            public int getViewTypeCount(){return id>0?4:1;}
            public long getItemId(int n){return n;}
            public boolean hasStableIds(){return false;}
        };
    }
}
