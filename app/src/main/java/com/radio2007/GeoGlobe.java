package com.radio2007;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

// Orthographic projection; only real catalog coordinates become selectable dots.
final class GeoGlobe extends View {
    interface Pick {void picked(Station station);}
    private final Paint p=new Paint(3);
    private final Skin skin;
    private final List<Station> stations;
    private final Pick pick;
    private final List<Dot> dots=new ArrayList<>();
    private double lat=18,lon=0;
    private float downX,downY,lastX,lastY;
    private boolean moved;
    private float zoom=1;
    private final ScaleGestureDetector scale;
    private static final class Dot {final Station station;final float x,y;Dot(Station s,float x,float y){station=s;this.x=x;this.y=y;}}
    GeoGlobe(Context c,Skin skin,List<Station> stations,Station selected,Pick pick){
        super(c);this.skin=skin;this.stations=new ArrayList<>(stations);this.pick=pick;
        if(selected!=null&&selected.hasGeo()){lat=selected.lat;lon=selected.lon;}
        scale=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){zoom=Math.max(1,Math.min(5,zoom*d.getScaleFactor()));moved=true;invalidate();return true;}
        });
        setContentDescription("Radio globe");
    }
    private float radius(){return Math.min(getWidth(),getHeight())*.46f*zoom;}
    private double[] project(double latitude,double longitude){
        double a=Math.toRadians(latitude),b=Math.toRadians(longitude-lon),l=Math.toRadians(lat);
        double z=Math.sin(l)*Math.sin(a)+Math.cos(l)*Math.cos(a)*Math.cos(b);
        return new double[]{getWidth()/2.0+radius()*Math.cos(a)*Math.sin(b),getHeight()/2.0-radius()*(Math.cos(l)*Math.sin(a)-Math.sin(l)*Math.cos(a)*Math.cos(b)),z};
    }
    private void line(Canvas c,double[] a,double[] b){if(a[2]>=0&&b[2]>=0)c.drawLine((float)a[0],(float)a[1],(float)b[0],(float)b[1],p);}
    @Override protected void onDraw(Canvas c){
        c.drawColor(skin.bg);float x=getWidth()/2f,y=getHeight()/2f,r=radius();
        p.setStyle(Paint.Style.FILL);p.setColor(skin.panel);c.drawCircle(x,y,r,p);
        p.setStyle(Paint.Style.STROKE);p.setColor(skin.edge);p.setStrokeWidth(1.5f);
        for(int a=-60;a<=60;a+=30){double[] old=project(a,-180);for(int b=-175;b<=180;b+=5){double[] n=project(a,b);line(c,old,n);old=n;}}
        for(int b=-180;b<180;b+=30){double[] old=project(-90,b);for(int a=-85;a<=90;a+=5){double[] n=project(a,b);line(c,old,n);old=n;}}
        p.setStrokeWidth(2);
        for(float[] polygon:WorldView.LAND){
            for(int i=0;i<polygon.length;i+=2){
                int j=(i+2)%polygon.length;
                double fromLon=polygon[i],toLon=polygon[j],fromLat=polygon[i+1],toLat=polygon[j+1];
                if(toLon-fromLon>180)toLon-=360;if(fromLon-toLon>180)toLon+=360;
                int steps=Math.max(1,(int)Math.ceil(Math.max(Math.abs(toLon-fromLon),Math.abs(toLat-fromLat))/3));
                double[] old=project(fromLat,fromLon);
                for(int k=1;k<=steps;k++){double f=k/(double)steps;double[] n=project(fromLat+f*(toLat-fromLat),fromLon+f*(toLon-fromLon));line(c,old,n);old=n;}
            }
        }
        c.drawCircle(x,y,r,p);p.setStyle(Paint.Style.FILL);p.setColor(skin.accent);
        dots.clear();
        for(Station s:stations){
            if(!s.hasGeo())continue;
            double[] d=project(s.lat,s.lon);
            if(d[2]<0||d[0]<0||d[0]>getWidth()||d[1]<0||d[1]>getHeight())continue;
            float dx=(float)d[0],dy=(float)d[1];dots.add(new Dot(s,dx,dy));p.setAlpha(150);c.drawCircle(dx,dy,3.8f,p);
        }
        p.setAlpha(255);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        scale.onTouchEvent(e);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:downX=lastX=e.getX();downY=lastY=e.getY();moved=false;return true;
            case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_POINTER_UP:moved=true;return true;
            case MotionEvent.ACTION_MOVE:
                if(Math.hypot(e.getX()-downX,e.getY()-downY)>8)moved=true;
                if(moved&&!scale.isInProgress()&&e.getPointerCount()==1){lon=(lon-(e.getX()-lastX)*90/Math.max(1,radius()))%360;lat=Math.max(-85,Math.min(85,lat+(e.getY()-lastY)*90/Math.max(1,radius())));invalidate();}
                lastX=e.getX();lastY=e.getY();return true;
            case MotionEvent.ACTION_UP:
                if(!moved){Dot best=null;double distance=28*getResources().getDisplayMetrics().density;for(Dot d:dots){double delta=Math.hypot(d.x-e.getX(),d.y-e.getY());if(delta<distance){best=d;distance=delta;}}if(best!=null)pick.picked(best.station);performClick();}return true;
            default:return true;
        }
    }
    @Override public boolean performClick(){super.performClick();return true;}
    static double distance(Station a,Station b){
        double x=Math.toRadians(b.lat-a.lat),y=Math.toRadians(b.lon-a.lon);
        double h=Math.sin(x/2)*Math.sin(x/2)+Math.cos(Math.toRadians(a.lat))*Math.cos(Math.toRadians(b.lat))*Math.sin(y/2)*Math.sin(y/2);
        return 6371*2*Math.asin(Math.sqrt(Math.max(0,Math.min(1,h))));
    }
}
