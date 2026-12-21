package io.github.alexiaxaxa.orbitfeed;

import java.util.*;

public class CoreTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        check(XSource.names("@sky https://x.com/sky @Moon").equalsIgnoreCase("sky,Moon"));
        try{XSource.names("a,b,c,d,e,f,g");throw new AssertionError();}catch(IllegalArgumentException expected){}
        XSource.Post a=new XSource.Post("sky","98","test",100);
        XSource.Post b=new XSource.Post("sky","103","test",100);
        check(XSource.NEWEST.compare(b,a)<0);
        check(a.link().equals("https://x.com/sky/status/98"));
        XProfile profile=XProfile.parse("sky","Night Sky / @sky","https://pbs.twimg.com/profile_images/123/Ab_400x400.jpg");
        check(profile.display.equals("Night Sky"));
        check(profile.avatar.equals("profile_images/123/Ab_bigger.jpg"));
        check(XProfile.parse("sky","", "https://example.org/profile_images/123/Ab.jpg").avatar.isEmpty());
        Board.Tile t=new Board.Tile();t.target="sky,Moon";
        XFeed.select(t,XFeed.PREV);check(t.count==2);
        XFeed.select(t,XFeed.NEXT);check(t.count==1);
        XFeed.select(t,XFeed.ALL);check(t.count==0);
        XFeed.select(t,2);check(t.count==2);
        XFeed.select(t,9);check(t.count==2);
        String[] labels=Accounts.labels(t.target.split(","),Collections.singletonList(
            new XSource.Post("sky","98","test",100,Collections.emptyList(),profile)));
        check(Arrays.equals(labels,new String[]{"All accounts","Night Sky  ·  @sky","@Moon"}));
        check(!EdgeArt.eligible(0,60000,12));
        check(!EdgeArt.eligible(4000,5000,10));
        check(!EdgeArt.eligible(5000,60000,3));
        check(EdgeArt.eligible(5000,60000,10));
        XColors colors=new XColors(t);
        check(colors.get("sky")!=colors.get("Moon"));
        check(colors.get("Sky")==colors.get("sky"));
        check(XRules.pattern("new").matcher("a new release").find());
        check(!XRules.pattern("new").matcher("news").find());
        check(XRules.pattern("c++").matcher("use c++").find());
        System.out.println("PASS: handles, order, links, avatars, filters, colors, keyword boundaries");
    }
}
