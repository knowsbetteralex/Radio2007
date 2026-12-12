package com.radio2007;
import androidx.media3.common.C;
import androidx.media3.exoplayer.audio.TeeAudioProcessor;
import java.io.IOException;
import java.nio.*;
import java.util.concurrent.CompletableFuture;

// Capture decoded PCM only on request, never microphone audio.
final class RecognitionCapture implements TeeAudioProcessor.AudioBufferSink {
    private int rate,channels,encoding,used;
    private byte[] pcm;
    private CompletableFuture<byte[]> pending;
    synchronized CompletableFuture<byte[]> begin(){
        cancel();pending=new CompletableFuture<>();return pending;
    }
    synchronized void cancel(){
        if(pending!=null)pending.cancel(false);
        pending=null;pcm=null;used=0;
    }
    synchronized void cancel(CompletableFuture<byte[]> request){if(pending==request)cancel();}
    private void fail(String message){
        if(pending!=null)pending.completeExceptionally(new IOException(message));
        pending=null;pcm=null;used=0;
    }
    @Override public synchronized void flush(int sampleRateHz,int channelCount,int encoding){
        if(pending!=null&&used>0)fail("Audio format changed");
        rate=sampleRateHz;channels=channelCount;this.encoding=encoding;
    }
    @Override public synchronized void handleBuffer(ByteBuffer buffer){
        if(pending==null)return;
        if(encoding!=C.ENCODING_PCM_16BIT||rate<8000||rate>192000||channels<1||channels>16){
            fail("Unsupported PCM format");return;
        }
        if(pcm==null){pcm=new byte[rate*10*2];used=0;}
        ByteBuffer b=buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        while(b.remaining()>=channels*2&&used<pcm.length){
            int sum=0;for(int i=0;i<channels;i++)sum+=b.getShort();
            short mono=(short)(sum/channels);
            pcm[used++]=(byte)mono;pcm[used++]=(byte)(mono>>8);
        }
        if(used==pcm.length){
            byte[] wave=wav(pcm,rate);
            CompletableFuture<byte[]> result=pending;pending=null;pcm=null;used=0;result.complete(wave);
        }
    }
    static byte[] wav(byte[] mono,int rate){
        ByteBuffer b=ByteBuffer.allocate(44+mono.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{'R','I','F','F'}).putInt(36+mono.length);
        b.put(new byte[]{'W','A','V','E','f','m','t',' '}).putInt(16);
        b.putShort((short)1).putShort((short)1).putInt(rate).putInt(rate*2);
        b.putShort((short)2).putShort((short)16);
        b.put(new byte[]{'d','a','t','a'}).putInt(mono.length).put(mono);
        return b.array();
    }
}
