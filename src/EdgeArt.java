package io.github.alexiaxaxa.orbitfeed;

import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import java.io.*;

// Serve only the public "new" artwork to the home app. The launcher's request
// for the final row is a hint, not a touch event. Never block it on a feed request.
public class EdgeArt extends ContentProvider {
    static final String AUTHORITY="io.github.alexiaxaxa.orbitfeed.art";
    static Uri uri(int id){return Uri.parse("content://"+AUTHORITY+"/new/"+id);}
    static Bitmap mark(){
        Bitmap b=Bitmap.createBitmap(312,96,Bitmap.Config.ARGB_8888);
        new NewLoader().draw(new Canvas(b),156,48,96,0,false);
        return b;
    }
    static boolean bind(Context c,int id,RemoteViews row){
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo result=c.getPackageManager().resolveActivity(home,PackageManager.MATCH_DEFAULT_ONLY);
        if(result==null||result.activityInfo==null||"android".equals(result.activityInfo.packageName))return false;
        try{
            Uri path=uri(id);
            c.grantUriPermission(result.activityInfo.packageName,path,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            row.setImageViewBitmap(R.id.xmark,null);
            row.setImageViewUri(R.id.xmark,path);
            return true;
        }catch(SecurityException unavailable){return false;}
    }
    public boolean onCreate(){return true;}
    public String getType(Uri uri){return "image/png";}
    public Cursor query(Uri u,String[] p,String s,String[] a,String o){return null;}
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public ParcelFileDescriptor openFile(Uri path,String mode)throws FileNotFoundException{
        int id;
        try{id=Integer.parseInt(path.getLastPathSegment());}
        catch(NumberFormatException e){throw new FileNotFoundException();}
        if(!"r".equals(mode)||id<=0||!path.equals(uri(id)))throw new FileNotFoundException();
        Context c=getContext();
        BoardProvider.queue.execute(()->check(c,id));
        return openPipeHelper(path,"image/png",null,id,(pipe,u,type,opts,widget)->{
            try(OutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(pipe)){
                mark().compress(Bitmap.CompressFormat.PNG,100,out);
            }catch(IOException ignored){}
        });
    }
    static boolean eligible(long age,long sinceRequest,int count){
        return count>=6&&age>=2000&&sinceRequest>=30000;
    }
    static void check(Context c,int id){
        SharedPreferences p=Board.prefs(c);
        int slot=p.getInt("widget"+id,0);
        if(slot<=0||p.getBoolean("menu"+id,false))return;
        long now=System.currentTimeMillis();
        Board b=Board.read(c,slot);
        if(b.tiles.isEmpty())return;
        Board.Tile t=b.tiles.get(0);
        if(!eligible(now-p.getLong("draw"+id,now),now-p.getLong("edge"+slot,0),XFeed.filtered(t).size()))return;
        if(!c.getSystemService(PowerManager.class).isInteractive())return;
        p.edit().putLong("edge"+slot,now).apply();
        android.util.Log.i("OrbitFeed","End row requested a refresh");
        XJob.now(c,slot,t.key);
    }
}
