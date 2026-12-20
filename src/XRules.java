package io.github.alexiaxaxa.orbitfeed;

import java.util.*;
import java.util.regex.Pattern;
import org.json.*;

final class XRules {
    private final JSONObject values;
    private final Map<String,List<Pattern>> patterns=new HashMap<>();
    XRules(Board.Tile tile){
        JSONObject data=null;
        if(tile!=null&&!tile.triggers.isEmpty())try{data=new JSONObject(tile.triggers);}catch(JSONException ignored){}
        values=data==null?new JSONObject():data;
    }
    String get(String author){return values.optString(author.toLowerCase(Locale.ROOT),"");}
    void set(String author,String input){
        String key=author.toLowerCase(Locale.ROOT);
        patterns.remove(key);
        if(input.trim().isEmpty())values.remove(key);
        else try{values.put(key,input.trim());}catch(JSONException e){throw new IllegalArgumentException(e);}
    }
    String encode(List<String> names){
        XRules saved=new XRules(null);
        for(String name:names)saved.set(name,get(name));
        return saved.values.length()==0?"":saved.values.toString();
    }
    private static String normalize(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[\\s\\p{Z}]+"," ").trim();}
    static Pattern pattern(String s){return Pattern.compile("(?<![\\p{L}\\p{M}\\p{N}_])"+Pattern.quote(s)+"(?![\\p{L}\\p{M}\\p{N}_])");}
    boolean matches(XSource.Post post){
        String key=post.name.toLowerCase(Locale.ROOT);
        if(!values.has(key))return false;
        List<Pattern> rules=patterns.get(key);
        if(rules==null){
            rules=new ArrayList<>();
            for(String raw:get(key).split("[,;\\r\\n]+")){
                String s=normalize(raw);
                if(!s.isEmpty())rules.add(pattern(s));
            }
            patterns.put(key,rules);
        }
        String text=normalize(post.text);
        for(Pattern pattern:rules)if(pattern.matcher(text).find())return true;
        return false;
    }
}
