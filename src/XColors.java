package io.github.alexiaxaxa.orbitfeed;

import java.util.*;

final class XColors {
    private static final int[] PALETTE={
        0xffffb37e,0xff85c4ff,0xffff91b1,0xffc7a6ff,0xff76e1cc,0xffe6e784,
        0xff81e693,0xffffd168
    };
    private final Map<String,Integer> assigned=new HashMap<>();
    private final Random random;
    XColors(Board.Tile t){
        random=t==null?new Random():new Random(t.key.hashCode());
        if(t==null||t.target.isEmpty())return;
        String[] people=t.target.toLowerCase(Locale.ROOT).split(",");
        for(int i=0;i<people.length&&i<t.authorColors.length();i++){
            int index=Character.digit(t.authorColors.charAt(i),16);
            if(index>=0&&index<PALETTE.length&&!assigned.containsValue(index))assigned.put(people[i],index);
        }
        for(String name:people)index(name);
    }
    void remove(String name){assigned.remove(name.toLowerCase(Locale.ROOT));}
    private int index(String name){
        String key=name.toLowerCase(Locale.ROOT);
        Integer saved=assigned.get(key);if(saved!=null)return saved;
        List<Integer> choices=new ArrayList<>();
        for(int i=0;i<PALETTE.length;i++)if(!assigned.containsValue(i))choices.add(i);
        int pick=choices.isEmpty()?random.nextInt(PALETTE.length):choices.get(random.nextInt(choices.size()));
        assigned.put(key,pick);return pick;
    }
    int get(String name){return PALETTE[index(name)];}
    String encode(List<String> names){
        StringBuilder out=new StringBuilder();for(String name:names)out.append(Character.forDigit(index(name),16));
        return out.toString();
    }
}
