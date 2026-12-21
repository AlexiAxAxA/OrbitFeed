// From Uiverse.io by SelfMadeSystem - https://uiverse.io/SelfMadeSystem/pretty-treefrog-77
// MIT License, Copyright (c) SelfMadeSystem (SelfMadeSystem)
package io.github.alexiaxaxa.orbitfeed;

import android.graphics.*;

final class NewLoader {
    private final Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] glyphs={new Path(),new Path(),new Path()};
    private final float[] lengths=new float[3];
    private final Matrix turn=new Matrix();
    private final LinearGradient[] inks=new LinearGradient[3];

    NewLoader(){
        Path n=glyphs[0],e=glyphs[1],w=glyphs[2];
        n.moveTo(8,55);n.lineTo(8,12);n.lineTo(8,31);
        n.cubicTo(10,2,54,1,54,31);n.lineTo(54,55);
        e.moveTo(9,32);e.lineTo(55,32);e.cubicTo(54,1,9,1,9,32);e.cubicTo(9,56,34,63,52,49);
        w.moveTo(4,12);w.lineTo(17,54);w.lineTo(32,20);w.lineTo(47,54);w.lineTo(60,12);
        int[] from={0xff973bed,0xffffc800,0xff00e0ed},to={0xff007cff,0xffff00ff,0xff00da72};
        for(int i=0;i<3;i++){
            lengths[i]=new PathMeasure(glyphs[i],false).getLength();
            inks[i]=new LinearGradient(0,62,0,2,from[i],to[i],Shader.TileMode.CLAMP);
        }
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);stroke.setStrokeJoin(Paint.Join.ROUND);
    }
    void draw(Canvas canvas,float centerX,float centerY,float height,long millis,boolean animate){
        float seconds=(millis%8000)/1000f,s=seconds%2;
        float eased=(1-(float)Math.cos(Math.PI*s))/2;
        turn.setRotate(-270*((int)(seconds/2)+(s<1?eased:1)),32,32);
        inks[1].setLocalMatrix(turn);
        canvas.save();canvas.translate(centerX,centerY);canvas.scale(height/64,height/64);canvas.translate(-104,-32);
        for(int i=0;i<3;i++){
            float len=lengths[i];
            float dash=len*(i==1?.75f:.997f)*(1-eased);
            stroke.setPathEffect(animate?new DashPathEffect(new float[]{Math.max(.01f,dash),Math.max(.01f,len-dash)},len*(365-180*s)/360):null);
            stroke.setStrokeWidth(i==1?10:8);stroke.setShader(inks[i]);
            canvas.drawPath(glyphs[i],stroke);canvas.translate(72,0);
        }
        canvas.restore();
    }
}
