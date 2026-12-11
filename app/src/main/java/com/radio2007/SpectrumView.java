package com.radio2007;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.media.audiofx.Visualizer;
import android.os.SystemClock;
import android.view.View;

// Actual FFT/waveform from the playback audio session, never microphone samples.
final class SpectrumView extends View {
    private final Paint p=new Paint(3);
    private final float[] bars=new float[32],peaks=new float[32];
    private Visualizer visualizer;
    private byte[] fft,wave;
    private Skin skin;
    private int mode,session=-1;
    private boolean running;
    private long retryAt;
    SpectrumView(Context c,Skin s,int m){super(c);skin=s;mode=m;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void active(boolean yes){running=yes;if(!yes)release();invalidate();}
    void release(){
        if(visualizer!=null){try{visualizer.setEnabled(false);}catch(Exception ignored){}try{visualizer.release();}catch(Exception ignored){}}
        visualizer=null;session=-1;java.util.Arrays.fill(bars,0);java.util.Arrays.fill(peaks,0);
    }
    private boolean connect(){
        int id=RadioService.audioSession();
        if(id<=0||getContext().checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return false;
        if(visualizer!=null&&session==id)return true;
        if(SystemClock.elapsedRealtime()<retryAt)return false;
        release();
        try{
            visualizer=new Visualizer(id);int[] sizes=Visualizer.getCaptureSizeRange();
            int size=Math.min(sizes[1],Math.max(sizes[0],1024));
            visualizer.setCaptureSize(size);visualizer.setScalingMode(Visualizer.SCALING_MODE_NORMALIZED);
            visualizer.setEnabled(true);fft=new byte[size];wave=new byte[size];session=id;return true;
        }catch(Exception e){release();retryAt=SystemClock.elapsedRealtime()+3000;return false;}
    }
    @Override protected void onDraw(Canvas c){
        if(mode==0||!running)return;
        if(!connect()){postInvalidateDelayed(1000);return;}
        float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        try{
            p.setColor(skin.accent);p.setAlpha(160);p.setStrokeWidth(2);p.setStyle(Paint.Style.FILL);
            if(mode==3){
                if(visualizer.getWaveForm(wave)==Visualizer.SUCCESS){
                    Path path=new Path();
                    for(int i=0;i<wave.length;i+=4){float x=w*i/(wave.length-1),y=h*.50f+(((wave[i]&255)-128)/128f)*h*.38f;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
                    p.setStyle(Paint.Style.STROKE);c.drawPath(path,p);
                }
            }else if(visualizer.getFft(fft)==Visualizer.SUCCESS){
                int maxBin=fft.length/2-1;
                for(int i=0;i<bars.length;i++){
                    int lo=Math.max(1,(int)Math.pow(maxBin,(double)i/bars.length));
                    int hi=Math.max(lo+1,(int)Math.pow(maxBin,(double)(i+1)/bars.length));
                    float power=0;
                    for(int j=lo;j<hi&&j<=maxBin;j++)power=Math.max(power,(float)Math.hypot(fft[2*j],fft[2*j+1]));
                    float value=(float)Math.min(1,Math.log1p(power)/Math.log(129));
                    bars[i]=Math.max(value,bars[i]*.80f);peaks[i]=Math.max(bars[i],peaks[i]-.025f);
                }
                float bw=w/bars.length;
                for(int i=0;i<bars.length;i++){
                    float left=i*bw+1,right=(i+1)*bw-1,height=bars[i]*h*.78f;
                    if(mode==1){
                        c.drawRect(left,h-height,right,h,p);c.drawRect(left,h-peaks[i]*h*.78f-2,right,h-peaks[i]*h*.78f,p);
                    }else if(mode==2){
                        for(float y=h-3;y>h-height;y-=6)c.drawRect(left,y-3,right,y,p);
                    }else{
                        c.drawRect(left,h/2-height*.5f,right,h/2+height*.5f,p);
                    }
                }
            }
        }catch(Exception e){release();retryAt=SystemClock.elapsedRealtime()+3000;}
        p.setAlpha(255);p.setStyle(Paint.Style.FILL);postInvalidateDelayed(45);
    }
    @Override protected void onDetachedFromWindow(){release();super.onDetachedFromWindow();}
}
