package io.github.alexiaxaxa.orbitfeed;

import android.content.*;
import java.util.*;

final class Board {
    static class Tile {
        String key=UUID.randomUUID().toString(), type="xfeed",target="",path="",unit="",stamp="",authorColors="",triggers="";
        int interval=60,count;
        long checked;
    }
    final List<Tile> tiles=new ArrayList<>();
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("feeds",0);}
    Tile find(String key){return !tiles.isEmpty()&&tiles.get(0).key.equals(key)?tiles.get(0):null;}
    static Board read(Context c,int slot){
        Board b=new Board();SharedPreferences p=prefs(c);String k=slot+".";
        if(!p.contains(k+"key"))return b;
        Tile t=new Tile();t.key=p.getString(k+"key","");
        t.target=p.getString(k+"names","");t.path=p.getString(k+"posts","");
        t.authorColors=p.getString(k+"colors","");t.triggers=p.getString(k+"words","");
        t.unit=p.getString(k+"error","");t.stamp=p.getString(k+"time","");
        t.checked=p.getLong(k+"checked",0);t.count=p.getInt(k+"filter",0);t.interval=p.getInt(k+"interval",60);
        b.tiles.add(t);return b;
    }
    void save(Context c,int slot){
        Tile t=tiles.get(0);String k=slot+".";
        prefs(c).edit().putString(k+"key",t.key).putString(k+"names",t.target).putString(k+"posts",t.path)
            .putString(k+"colors",t.authorColors).putString(k+"words",t.triggers).putString(k+"error",t.unit)
            .putString(k+"time",t.stamp).putLong(k+"checked",t.checked).putInt(k+"filter",t.count)
            .putInt(k+"interval",t.interval).apply();
    }
}
