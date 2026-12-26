package com.peachice.whitedragon;
import android.graphics.*;
import android.content.Context;

/** Equipped ComicBubble skin and font drawn inside any scene canvas.
 * This is display-only: no click zones, timers, wager changes, or shared Paint mutations. */
final class CasinoSpeechBubble {
    private static final ThreadLocal<Renderer> LOCAL=new ThreadLocal<Renderer>(){
        @Override protected Renderer initialValue(){return new Renderer();}
    };
    private CasinoSpeechBubble(){}
    static RectF draw(Canvas c,Paint ignored,Typeface font,String dialogue,float centerX,float topY,float maxWidth,float size,boolean tailLeft){
        return draw(c,ignored,font,dialogue,centerX,topY,maxWidth,size,centerX+(tailLeft?-maxWidth:maxWidth),topY+size*3);
    }
    static RectF draw(Canvas c,Paint ignored,Typeface font,String dialogue,float centerX,float topY,float maxWidth,float size,float anchorX,float anchorY){
        if(dialogue==null||dialogue.isEmpty()||maxWidth<=0||size<=0)return new RectF(centerX,topY,centerX,topY);
        return LOCAL.get().draw(null,c,font,dialogue,centerX,topY,maxWidth,Float.POSITIVE_INFINITY,size,anchorX,anchorY);
    }
    static RectF draw(Context context,Canvas c,Paint ignored,Typeface font,String dialogue,float centerX,float topY,float maxWidth,float size,float anchorX,float anchorY){
        return compact(context,c,ignored,font,dialogue,centerX,topY,maxWidth,Float.POSITIVE_INFINITY,size,anchorX,anchorY);
    }
    /** Compact footer and HUD speech retains the original available height. */
    static RectF compact(Context context,Canvas c,Paint ignored,Typeface font,String dialogue,float centerX,float topY,float maxWidth,float maxHeight,float size,float anchorX,float anchorY){
        if(dialogue==null||dialogue.isEmpty()||maxWidth<=0||maxHeight<=0||size<=0)return new RectF(centerX,topY,centerX,topY);
        return LOCAL.get().draw(context,c,font,dialogue,centerX,topY,maxWidth,maxHeight,size,anchorX,anchorY);
    }
    private static final class Renderer {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final RectF box=new RectF();
        final Path shape=new Path(),tail=new Path(),starPath=new Path();
        private static final java.awt.font.FontRenderContext FRC=new java.awt.font.FontRenderContext(null,true,true);
        private Typeface chosenFace,missingFace;private boolean runFallback;
        private float measure(String text){
            if(!runFallback)return p.measureText(text);
            float width=0;for(int i=0;i<text.length();){
                boolean fits=chosenFace.font.canDisplay(text.codePointAt(i));int next=i+Character.charCount(text.codePointAt(i));
                while(next<text.length()&&chosenFace.font.canDisplay(text.codePointAt(next))==fits)next+=Character.charCount(text.codePointAt(next));
                java.awt.Font type=(fits?chosenFace:missingFace).font.deriveFont(p.size);
                width+=(float)type.getStringBounds(text.substring(i,next),FRC).getWidth();i=next;
            }return width;
        }
        private void line(Canvas c,String text,float center,float baseline){
            if(!runFallback){c.drawText(text,center,baseline,p);return;}
            float x=center-measure(text)*.5f;p.setTextAlign(Paint.Align.LEFT);
            for(int i=0;i<text.length();){
                boolean fits=chosenFace.font.canDisplay(text.codePointAt(i));int end=i+Character.charCount(text.codePointAt(i));
                while(end<text.length()&&chosenFace.font.canDisplay(text.codePointAt(end))==fits)end+=Character.charCount(text.codePointAt(end));
                p.setTypeface(fits?chosenFace:missingFace);String run=text.substring(i,end);c.drawText(run,x,baseline,p);
                x+=p.measureText(run);i=end;
            }p.setTypeface(chosenFace);p.setTextAlign(Paint.Align.CENTER);
        }
        private CasinoSpeechLayout sceneLayout(int skin,String text,float maxWidth,float size,float fontHeight,float unit,CasinoSpeechLayout.Width measure){
            if(skin==0)return new CasinoSpeechLayout(text,maxWidth,size,fontHeight,measure);
            RectF probe=new RectF(0,0,100,100),doubleProbe=new RectF(0,0,200,200);
            float rx=(ComicBubble.customTextInsetX(skin,doubleProbe,unit)-ComicBubble.customTextInsetX(skin,probe,unit))/100f;
            float ry=(ComicBubble.customTextInsetY(skin,doubleProbe,unit)-ComicBubble.customTextInsetY(skin,probe,unit))/100f;
            if(rx<=0||ry<=0)return new CasinoSpeechLayout(text,maxWidth,size,fontHeight,measure,ComicBubble.customTextInsetX(skin,probe,unit),ComicBubble.customTextInsetY(skin,probe,unit));
            // In the delivered oval/cloud artwork, the central 60% rectangle
            // is blank and opaque. Use that verified scene safe region rather
            // than chat's more conservative multiline message margins.
            rx=Math.min(.20f,rx);ry=Math.min(.20f,ry);
            CasinoSpeechLayout rows=new CasinoSpeechLayout(text,maxWidth,size,fontHeight,measure,maxWidth*rx,0);
            float widest=0;for(String row:rows.lines)widest=Math.max(widest,measure.of(row));
            float bodyW=Math.min(maxWidth,Math.max(size*3.3f,widest/(1-2*rx)+1));
            float bodyH=(rows.lines.length*rows.lineHeight)/(1-2*ry)+1;
            return new CasinoSpeechLayout(text,bodyW,size,fontHeight,measure,bodyW*rx,bodyH*ry);
        }
        RectF draw(Context context,Canvas c,Typeface font,String dialogue,float centerX,float topY,float maxWidth,float maxHeight,float size,float anchorX,float anchorY){
            int skin=context==null?0:ComicBubble.equippedSkin(),fontId=context==null?0:ComicBubble.equippedFont();
            chosenFace=fontId==0?font:ComicBubble.font(context,fontId);if(chosenFace==null)chosenFace=Typeface.DEFAULT;
            runFallback=fontId!=0&&chosenFace.font.canDisplayUpTo(dialogue)>=0;missingFace=Typeface.create("Dialog",chosenFace.font.getStyle());
            p.setShader(null);p.setStyle(Paint.Style.FILL);p.setTypeface(chosenFace);p.setTextAlign(Paint.Align.CENTER);
            float ascent=0,descent=0,unit=1;CasinoSpeechLayout layout;
            // Keep the text legible and inside the actual reserved scene area. The
            // corners scale to the available space, not the text into corner art.
            while(true){
                p.setTextSize(size);java.awt.font.LineMetrics lm=p.font().getLineMetrics(dialogue,FRC);ascent=-lm.getAscent();descent=lm.getDescent();if(runFallback){java.awt.font.LineMetrics fm=missingFace.font.deriveFont(size).getLineMetrics(dialogue,FRC);ascent=Math.min(ascent,-fm.getAscent());descent=Math.max(descent,fm.getDescent());}
                unit=size/15f;
                float artUnit=Math.min(unit,Math.max(unit*.40f,maxWidth/260f));
                if(Float.isFinite(maxHeight))artUnit=Math.min(artUnit,Math.max(unit*.32f,maxHeight/77f));
                if(skin>0&&!Float.isFinite(maxHeight))maxHeight=new CasinoSpeechLayout(dialogue,maxWidth,size,descent-ascent,this::measure).height+size*1.4f;
                layout=sceneLayout(skin,dialogue,maxWidth,size,descent-ascent,artUnit,this::measure);
                if(layout.height<=maxHeight||size<=7){unit=skin>0?artUnit:unit;break;}
                size-=.5f;
            }
            if(layout.height>maxHeight){
                // Only pathological overlong footer text needs an ellipsis; preserve
                // code points, all normal remarks, and the fixed neighbouring controls.
                int keep=(int)Math.floor((maxHeight-2*layout.padY)/layout.lineHeight);
                if(keep<1)return new RectF(centerX,topY,centerX,topY);
                keep=Math.min(keep,layout.lines.length);
                StringBuilder limited=new StringBuilder();
                for(int i=0;i<keep-1;i++)limited.append(layout.lines[i]).append('\n');
                String last=layout.lines[keep-1],ellipsis="\u2026";
                while(!last.isEmpty()&&measure(last+ellipsis)>Math.max(1,layout.width-2*layout.padX))
                    last=SpeechLineBreak.dropLastCluster(last);
                limited.append(last).append(ellipsis);
                layout=new CasinoSpeechLayout(limited.toString(),layout.width,size,descent-ascent,this::measure,layout.padX,layout.padY);
                if(layout.height>maxHeight)return new RectF(centerX,topY,centerX,topY);
            }
            box.set(centerX-layout.width/2,topY,centerX+layout.width/2,topY+layout.height);
            if(skin>0&&ComicBubble.drawSkin(context,c,skin,box,anchorX,anchorY,unit,p)){
                p.setTypeface(fontId==0?font:ComicBubble.font(context,fontId));p.setTextSize(size);p.setColor(ComicBubble.textColor(skin));p.setTextAlign(Paint.Align.CENTER);
                float baseline=box.top+layout.padY+layout.lineHeight*.5f-(ascent+descent)*.5f;
                for(int i=0;i<layout.lines.length;i++)line(c,layout.lines[i],centerX,baseline+i*layout.lineHeight);
                float[] tip=ComicBubble.skinTailAnchor(context,skin,box,anchorX,anchorY,unit);
                return tip==null?new RectF(box.left,box.top,box.right,box.bottom):new RectF(Math.min(box.left,tip[2]),Math.min(box.top,tip[3]),Math.max(box.right,tip[2]),Math.max(box.bottom,tip[3]));
            }
            float radius=Math.min(box.width(),box.height())*.47f;
            shape.reset();shape.addRoundRect(box,radius,radius,Path.Direction.CW);
            BubbleTail b=BubbleTail.compute(box.left,box.top,box.right,box.bottom,anchorX,anchorY,10*unit,6*unit,false,radius);
            tail.reset();tail.moveTo(b.x1,b.y1);tail.lineTo(b.tipX,b.tipY);tail.lineTo(b.x2,b.y2);tail.close();shape.op(tail,Path.Op.UNION);
            // Same solid white-lavender balloon, outline, gradient and soft shadow as ComicBubble skin 0.
            p.setColor(0x12583b76);c.save();c.translate(0,3*unit);c.drawPath(shape,p);c.restore();
            p.setColor(0x28583b76);c.save();c.translate(0,1.5f*unit);c.drawPath(shape,p);c.restore();
            p.setColor(Color.WHITE);p.setAlpha(255);
            p.setShader(new LinearGradient(0,box.top,0,box.bottom,new int[]{ComicBubble.topColor(0),ComicBubble.fillColor(0),ComicBubble.fillColor(0)},new float[]{0,.75f,1},Shader.TileMode.CLAMP));
            c.drawPath(shape,p);p.setShader(null);
            p.setColor(ComicBubble.strokeColor(0));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.6f*unit);p.setStrokeJoin(Paint.Join.ROUND);c.drawPath(shape,p);
            p.setStyle(Paint.Style.FILL);p.setColor(0xffd3bde9);
            float x=box.left+8*unit,y=box.top+8*unit,r=3*unit;
            starPath.reset();starPath.moveTo(x,y-r);starPath.lineTo(x+r*.28f,y-r*.28f);starPath.lineTo(x+r,y);starPath.lineTo(x+r*.28f,y+r*.28f);
            starPath.lineTo(x,y+r);starPath.lineTo(x-r*.28f,y+r*.28f);starPath.lineTo(x-r,y);starPath.lineTo(x-r*.28f,y-r*.28f);starPath.close();c.drawPath(starPath,p);
            p.setColor(ComicBubble.textColor(0));p.setTextAlign(Paint.Align.CENTER);
            float baseline=box.top+layout.padY+layout.lineHeight*.5f-(ascent+descent)*.5f;
            for(int i=0;i<layout.lines.length;i++)line(c,layout.lines[i],centerX,baseline+i*layout.lineHeight);
            return new RectF(Math.min(box.left,b.tipX),Math.min(box.top,b.tipY),Math.max(box.right,b.tipX),Math.max(box.bottom,b.tipY));
        }
    }
}
