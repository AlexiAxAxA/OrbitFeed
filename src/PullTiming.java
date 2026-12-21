package io.github.alexiaxaxa.orbitfeed;

final class PullTiming {
    static boolean accept(long duration,long sinceLast){
        return duration>=2000 && duration<=7000 && sinceLast>=30000;
    }
}
