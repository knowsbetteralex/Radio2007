package com.radio2007;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;

// Lightweight schematic map. No map SDK, API key, location permission or remote tiles.
final class WorldView extends View {
    private final Paint p=new Paint(3);
    private Skin skin=Skin.SKINS[0];private Station station;
    private double center=0;
    private ValueAnimator animation;
    private static final float[][] LAND={
        {-168,66,-140,72,-104,73,-80,64,-55,51,-66,44,-81,25,-98,19,-115,30,-126,49,-150,60},
        {-82,12,-65,9,-49,-2,-35,-8,-49,-28,-66,-55,-74,-46,-78,-17},
        {-54,60,-45,60,-20,72,-27,82,-55,83,-69,76},
        {-12,36,-10,51,7,59,25,71,42,69,55,58,79,72,105,73,137,58,173,64,179,52,141,42,124,23,106,5,96,7,79,22,68,25,54,30,39,42,30,35,15,44,0,43},
        {-17,36,8,37,32,31,52,12,43,-13,28,-35,16,-32,7,-4,-10,7},
        {112,-11,134,-10,153,-23,151,-39,132,-36,115,-34},
        {46,-13,51,-16,48,-26,44,-23},
        {130,31,142,45,145,38,138,33},
        {166,-34,178,-37,171,-46,166,-45},
        {-180,-72,-110,-70,-40,-74,25,-68,100,-70,180,-72,180,-90,-180,-90}
    };
    WorldView(Context c){super(c);}
    void update(Skin s,Station next){
        skin=s;
        if(station==next){invalidate();return;}
        station=next;
        if(animation!=null)animation.cancel();
        if(next!=null&&next.hasGeo()){
            double delta=((next.lon-center+540)%360)-180;
            double start=center;
            animation=ValueAnimator.ofFloat(0,1);animation.setDuration(950);
            animation.addUpdateListener(a->{center=start+delta*(float)a.getAnimatedValue();invalidate();});
            animation.start();
        }else invalidate();
    }
    private float x(double longitude){return (float)((longitude-center)/360*getWidth()+getWidth()/2.0);}
    private float y(double latitude){return (float)((90-latitude)/180*getHeight());}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);c.drawColor(skin.bg);
        p.setColor(skin.edge);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);
        for(int lat=-60;lat<=60;lat+=30)c.drawLine(0,y(lat),getWidth(),y(lat),p);
        int start=(int)Math.floor(center/30)*30-180;
        for(int lon=start;lon<=start+390;lon+=30)c.drawLine(x(lon),0,x(lon),getHeight(),p);
        for(float[] polygon:LAND){
            int cycle=(int)Math.round(center/360);
            for(int k=cycle-1;k<=cycle+1;k++){
                Path path=new Path();
                for(int i=0;i<polygon.length;i+=2){
                    float px=x(polygon[i]+360*k),py=y(polygon[i+1]);
                    if(i==0)path.moveTo(px,py);else path.lineTo(px,py);
                }
                path.close();p.setStyle(Paint.Style.FILL);p.setColor(skin.panel);c.drawPath(path,p);
                p.setStyle(Paint.Style.STROKE);p.setColor(skin.edge);c.drawPath(path,p);
            }
        }
        p.setStyle(Paint.Style.FILL);
        if(station!=null&&station.hasGeo()){
            double longitude=station.lon+360*Math.round((center-station.lon)/360);
            float px=x(longitude),py=y(station.lat);
            p.setColor(skin.accent);p.setAlpha(70);c.drawCircle(px,py,15,p);p.setAlpha(255);c.drawCircle(px,py,5,p);
        }
        p.setColor(skin.muted);p.setTextSize(10*getResources().getDisplayMetrics().scaledDensity);
        c.drawText("RADIO EARTH  /  "+(station!=null&&station.hasGeo()?String.format(java.util.Locale.US,"%.2f, %.2f",station.lat,station.lon):"—"),8,getHeight()-8,p);
    }
    @Override protected void onDetachedFromWindow(){if(animation!=null)animation.cancel();super.onDetachedFromWindow();}
}
