package com.radio2007;

import android.app.PendingIntent;
import android.content.Intent;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

public class RadioService extends MediaSessionService {
    private MediaSession session;
    private static RadioService instance;
    private ExoPlayer radioPlayer;
    private final RecognitionCapture recognitionCapture=new RecognitionCapture();
    static RecognitionCapture capture(){return instance==null?null:instance.recognitionCapture;}
    private android.media.audiofx.Equalizer equalizer;
    private int eqSession=-1, preset=-1;
    static int audioSession(){return instance==null||instance.radioPlayer==null?0:instance.radioPlayer.getAudioSessionId();}
    private void closeEq(){if(equalizer!=null){try{equalizer.release();}catch(Exception ignored){}equalizer=null;}eqSession=-1;}
    private boolean ensureEq(){
        int id=audioSession();
        if(id<=0)return false;
        if(equalizer!=null&&eqSession==id)return true;
        closeEq();
        try{equalizer=new android.media.audiofx.Equalizer(0,id);eqSession=id;return true;}catch(Exception e){closeEq();return false;}
    }
    private void applyEq(){
        if(preset<0){if(equalizer!=null)try{equalizer.setEnabled(false);}catch(Exception ignored){}return;}
        if(!ensureEq())return;
        try{if(preset<equalizer.getNumberOfPresets()){equalizer.usePreset((short)preset);equalizer.setEnabled(true);}}catch(Exception ignored){}
    }
    static String[] presets(){
        if(instance==null||!instance.ensureEq())return new String[0];
        try{int n=instance.equalizer.getNumberOfPresets();String[] out=new String[n];for(short i=0;i<n;i++)out[i]=instance.equalizer.getPresetName(i);return out;}catch(Exception e){return new String[0];}
    }
    static void setPreset(int p){if(instance!=null){instance.preset=p;instance.applyEq();}}

    @Override public void onCreate() {
        super.onCreate();
        instance=this;
        preset=getSharedPreferences("radio",MODE_PRIVATE).getInt("audio_eq",-1);
        androidx.media3.exoplayer.DefaultRenderersFactory factory=new androidx.media3.exoplayer.DefaultRenderersFactory(this){
            @Override protected androidx.media3.exoplayer.audio.AudioSink buildAudioSink(android.content.Context context,boolean enableFloatOutput,boolean enableAudioTrackPlaybackParams){
                return new androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setAudioProcessors(new androidx.media3.common.audio.AudioProcessor[]{
                        new androidx.media3.exoplayer.audio.TeeAudioProcessor(recognitionCapture)
                    }).build();
            }
        };
        ExoPlayer player = new ExoPlayer.Builder(this,factory).build();
        radioPlayer=player;
        player.addListener(new androidx.media3.common.Player.Listener(){
            @Override public void onMediaItemTransition(androidx.media3.common.MediaItem item,int reason){recognitionCapture.cancel();}
        });
        player.addAnalyticsListener(new androidx.media3.exoplayer.analytics.AnalyticsListener(){
            @Override public void onAudioSessionIdChanged(EventTime eventTime,int audioSessionId){closeEq();applyEq();}
        });
        player.setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true);
        player.setHandleAudioBecomingNoisy(true);
        player.setWakeMode(C.WAKE_MODE_NETWORK);
        PendingIntent open = PendingIntent.getActivity(this, 0,
            new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        session = new MediaSession.Builder(this, player).setSessionActivity(open).build();
    }
    @Override public MediaSession onGetSession(MediaSession.ControllerInfo info) { return session; }
    @Override public void onDestroy() {
        recognitionCapture.cancel();
        closeEq();
        instance=null;
        if (session != null) {
            session.getPlayer().release();
            session.release();
            session = null;
        }
        super.onDestroy();
    }
}
