package com.radio2007;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final ExecutorService clicks=Executors.newSingleThreadExecutor();
    private final List<Station> all=new ArrayList<>(), shown=new ArrayList<>();
    private final Set<String> favorites=new HashSet<>();
    private final Map<String,Station> trash=new LinkedHashMap<>();
    private final Map<String,Track> savedTracks=new LinkedHashMap<>();
    private Station nearby;
    private String region="";
    private int spectrumMode=0;
    private Track currentTrack, recognizedTrack;
    private String recognizedStation="";
    private TextView recognizeButton;
    private boolean recognizing=false;
    private long recognitionGeneration;
    private java.util.concurrent.CompletableFuture<byte[]> captureRequest;
    private RecognitionCapture captureSource;
    private final ExecutorService recognitionIo=Executors.newSingleThreadExecutor();
    private final ExecutorService shareIo=Executors.newSingleThreadExecutor();
    private TextView trackHeart;
    private SpectrumView spectrum;
    private boolean resumed;
    private final String[] genres={"All","Alternative","Emo","Metal","Black metal","Punk / hardcore","Indie","Goth"};
    private android.content.SharedPreferences prefs;
    private ListenableFuture<MediaController> future;
    private MediaController player;
    private Station selected;
    private Skin skin;
    private int skinChoice=0,genre=0;
    private boolean compact=false,onlyFavorites=false,loading=false,ru=false,changing=false;
    private String query="",country="",catalogStatus="";
    private LinearLayout root,playerPanel;
    private TextView stationName,stationDetails,track,status,count,play,fav,decor;
    private EditText search;
    private ListView list;
    private WorldView map;
    private StationAdapter adapter;
    private Catalog catalog;
    private String tr(String en,String russian){return ru?russian:en;}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        ru=Locale.getDefault().getLanguage().equals("ru");
        prefs=getSharedPreferences("radio",MODE_PRIVATE);
        skinChoice=Math.max(0,Math.min(4,prefs.getInt("skin",0)));
        compact=prefs.getBoolean("compact",false);
        favorites.addAll(prefs.getStringSet("favorites",Collections.emptySet()));
        spectrumMode=Math.max(0,Math.min(4,prefs.getInt("spectrum",0)));
        loadCollections();
        try{Station s=new Station(new JSONObject(prefs.getString("station","{}")));if(s.valid()&&!isTrashed(s))selected=s;}catch(Exception ignored){}
        catalog=new Catalog(this);
        build();
        connect();
        handleShare(getIntent());
        io.execute(()->{
            List<Station> cached=catalog.cached();
            runOnUiThread(()->{
                if(isDestroyed())return;
                setStations(cached);
                if(cached.isEmpty())refresh();
                else {catalogStatus=tr("Saved catalog · refresh to update","Сохранённый каталог · обновите список");updateCount();}
            });
        });
    }
    private void connect(){
        future=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,RadioService.class))).buildAsync();
        future.addListener(()->{
            if(isDestroyed())return;
            try{
                player=future.get();
                player.addListener(new Player.Listener(){
                    @Override public void onEvents(Player p,Player.Events events){syncSelection();updatePlayer();}
                });
                syncSelection();updatePlayer();
            }catch(Exception e){status.setText(tr("Player unavailable","Проигрыватель недоступен"));}
        },getMainExecutorCompat());
    }
    private Executor getMainExecutorCompat(){return this::runOnUiThread;}
    private void syncSelection(){
        if(player==null)return;
        MediaItem m=player.getCurrentMediaItem();
        if(m==null||selected!=null&&selected.id.equals(m.mediaId))return;
        for(Station s:all)if(!isTrashed(s)&&s.id.equals(m.mediaId)){selected=s;persistStation();applySkin();return;}
    }
    private void build(){
        skin=Skin.pick(skinChoice,selected);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12),dp(6),dp(12),dp(6));root.setBackgroundColor(skin.bg);
        setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(dp(12)+insets.getSystemWindowInsetLeft(),dp(6)+insets.getSystemWindowInsetTop(),
                dp(12)+insets.getSystemWindowInsetRight(),dp(6)+insets.getSystemWindowInsetBottom());return insets.consumeSystemWindowInsets();
        });
        root.requestApplyInsets();
        LinearLayout header=row();
        TextView logo=txt("RADIO2007",26,skin.ink);logo.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
        header.addView(logo,new LinearLayout.LayoutParams(0,dp(44),1));
        header.addView(button("◈ "+tr("Skin","Скин"),v->chooseSkin()));
        header.addView(button("↻",v->refresh()));
        header.addView(button("⋮",v->libraryMenu()));
        root.addView(header);
        decor=txt(skin.mark+"   •   INTERNET RADIO   •   "+skin.mark,12,skin.accent);
        decor.setGravity(Gravity.CENTER);root.addView(decor,new LinearLayout.LayoutParams(-1,dp(22)));
        if(skin.checker)root.addView(new Checker(),new LinearLayout.LayoutParams(-1,dp(8)));

        LinearLayout body=new LinearLayout(this);
        boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        body.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));

        playerPanel=new LinearLayout(this);playerPanel.setOrientation(LinearLayout.VERTICAL);
        playerPanel.setPadding(dp(10),dp(6),dp(10),dp(8));playerPanel.setBackground(panel(skin.panel,skin.edge,compact?3:16));
        LinearLayout.LayoutParams pp=wide?new LinearLayout.LayoutParams(0,-1,0.95f):new LinearLayout.LayoutParams(-1,-2);
        pp.setMargins(0,dp(7),wide?dp(8):0,dp(5));body.addView(playerPanel,pp);
        map=new WorldView(this);
        FrameLayout visual=new FrameLayout(this);
        visual.addView(map,new FrameLayout.LayoutParams(-1,-1));
        spectrum=new SpectrumView(this,skin,spectrumMode);
        visual.addView(spectrum,new FrameLayout.LayoutParams(-1,-1));
        TextView visButton=button("▥",v->chooseSpectrum());
        visButton.setContentDescription(tr("Spectrum and equalizer","Спектр и эквалайзер"));
        FrameLayout.LayoutParams vp=new FrameLayout.LayoutParams(dp(42),dp(40),Gravity.TOP|Gravity.RIGHT);
        visual.addView(visButton,vp);
        playerPanel.addView(visual,new LinearLayout.LayoutParams(-1,dp(compact?70:wide?80:118)));
        spectrum.active(resumed&&spectrumMode!=0);
        stationName=txt("",compact?18:22,skin.ink);stationName.setTypeface(Typeface.DEFAULT,Typeface.BOLD);stationName.setMaxLines(2);
        playerPanel.addView(stationName);
        stationDetails=txt("",12,skin.muted);stationDetails.setMaxLines(2);playerPanel.addView(stationDetails);
        LinearLayout song=row();
        track=txt("",14,skin.accent);track.setMaxLines(3);
        song.addView(track,new LinearLayout.LayoutParams(0,-2,1));
        trackHeart=button("♡",v->saveCurrentTrack());
        trackHeart.setContentDescription(tr("Favorite track","Трек в избранное"));
        song.addView(trackHeart);
        recognizeButton=button("♫?",v->recognizeSong());
        recognizeButton.setContentDescription(tr("Recognize playing song","Распознать играющий трек"));
        recognizeButton.setOnLongClickListener(v->{recognitionChooser(true);return true;});
        song.addView(recognizeButton);playerPanel.addView(song);
        track.setOnClickListener(v->{if(currentTrack!=null)trackActions(currentTrack);});
        status=txt("",11,skin.muted);playerPanel.addView(status);
        LinearLayout controls=row();
        controls.addView(button("‹‹",v->step(-1)));
        play=button("▶",v->toggle());controls.addView(play,new LinearLayout.LayoutParams(0,dp(44),1));
        controls.addView(button("››",v->step(1)));
        fav=button("♡",v->favorite());controls.addView(fav);
        controls.addView(button("ⓘ",v->details()));
        playerPanel.addView(controls);

        LinearLayout browser=new LinearLayout(this);browser.setOrientation(LinearLayout.VERTICAL);
        body.addView(browser,wide?new LinearLayout.LayoutParams(0,-1,1.05f):new LinearLayout.LayoutParams(-1,0,1));
        search=new EditText(this);search.setSingleLine(true);search.setTextSize(15);search.setTextColor(skin.ink);
        search.setHintTextColor(skin.muted);search.setHint(tr("Search station, genre, country…","Станция, жанр, страна…"));
        search.setPadding(dp(10),0,dp(8),0);search.setBackground(panel(skin.panel,skin.edge,compact?3:10));search.setText(query);
        browser.addView(search,new LinearLayout.LayoutParams(-1,dp(42)));
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){query=s.toString();filter();}
            public void afterTextChanged(Editable e){}
        });
        LinearLayout filters=row();
        filters.addView(button(genre==0?tr("All genres","Все жанры"):genres[genre],v->chooseGenre()),new LinearLayout.LayoutParams(0,dp(40),1));
        String geoLabel=nearby!=null?tr("Nearby","Рядом"):!region.isEmpty()?region:country.isEmpty()?tr("Globe","Глобус"):country;
        TextView geo=button("◉ "+geoLabel,v->chooseCountry());geo.setSingleLine(true);geo.setEllipsize(android.text.TextUtils.TruncateAt.END);
        filters.addView(geo,new LinearLayout.LayoutParams(0,dp(40),1));
        filters.addView(button(onlyFavorites?"♥":"♡",v->{onlyFavorites=!onlyFavorites;rebuild();}));
        browser.addView(filters);
        count=txt("",11,skin.muted);count.setMaxLines(2);browser.addView(count);
        list=new ListView(this);list.setDivider(new android.graphics.drawable.ColorDrawable(skin.edge));list.setDividerHeight(dp(1));
        list.setCacheColorHint(Color.TRANSPARENT);adapter=new StationAdapter();list.setAdapter(adapter);
        list.setOnItemClickListener((parent,view,position,id)->{if(position<shown.size())start(shown.get(position));});
        list.setOnItemLongClickListener((parent,view,position,id)->{if(position<shown.size())stationMenu(shown.get(position));return true;});
        browser.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        filter();updatePlayer();
    }
    private void rebuild(){
        int pos=list==null?0:list.getFirstVisiblePosition();
        build();if(list!=null&&pos<shown.size())list.setSelection(pos);
    }
    private void applySkin(){Skin next=Skin.pick(skinChoice,selected);if(next!=skin)rebuild();}
    private LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private TextView txt(String value,int sp,int color){TextView v=new TextView(this);v.setText(value);v.setTextSize(sp);v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private TextView button(String label,View.OnClickListener action){
        TextView v=txt(label,14,skin.accent);v.setGravity(Gravity.CENTER);v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        v.setMinWidth(dp(42));v.setMinHeight(dp(40));v.setPadding(dp(8),dp(4),dp(8),dp(4));
        v.setBackground(panel(skin.panel,skin.edge,compact?3:9));v.setClickable(true);v.setFocusable(true);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(40));p.setMargins(dp(2),dp(2),dp(2),dp(2));v.setLayoutParams(p);
        v.setOnClickListener(action);return v;
    }
    private GradientDrawable panel(int color,int edge,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),edge);return d;}
    private class Checker extends View {
        final android.graphics.Paint p=new android.graphics.Paint();
        Checker(){super(MainActivity.this);}
        @Override protected void onDraw(android.graphics.Canvas c){int size=Math.max(1,getHeight()/2);for(int y=0;y<2;y++)for(int x=0;x*size<getWidth();x++){p.setColor((x+y)%2==0?skin.accent:skin.bg);c.drawRect(x*size,y*size,(x+1)*size,(y+1)*size,p);}}
    }
    private void refresh(){
        if(loading)return;loading=true;
        catalogStatus=tr("Updating catalog…","Обновление каталога…");updateCount();
        io.execute(()->{
            try{
                List<Station> result=catalog.refresh((stations,done,total,failed)->runOnUiThread(()->{
                    if(isDestroyed())return;catalogStatus=done+"/"+total+(failed>0?" · "+failed+" !":"");setStations(stations);
                }));
                runOnUiThread(()->{if(isDestroyed())return;loading=false;catalogStatus=tr("Updated","Обновлено");setStations(result);});
            }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;loading=false;catalogStatus=tr("Network error · tap ↻ to retry","Ошибка сети · нажмите ↻");updateCount();});}
        });
    }
    private void setStations(List<Station> result){all.clear();all.addAll(result);syncSelection();filter();}
    private void filter(){
        shown.clear();
        String q=query.trim().toLowerCase(Locale.ROOT);
        for(Station s:all){
            if(isTrashed(s))continue;
            if(onlyFavorites&&!favorites.contains(s.id))continue;
            if(!matchesGenre(s,genre)||!matchesGeo(s))continue;
            if(!q.isEmpty()&&!(s.name+" "+s.tags+" "+s.location()).toLowerCase(Locale.ROOT).contains(q))continue;
            shown.add(s);
        }
        if(adapter!=null)adapter.notifyDataSetChanged();updateCount();
    }
    private void updateCount(){if(count!=null)count.setText(shown.size()+" / "+all.size()+"  •  "+catalogStatus);}
    private boolean matchesGenre(Station s,int g){return g==0||genres[g].equals(s.genre())||(g==3&&s.genre().equals("Black metal"));}
    private boolean matchesGeo(Station s){
        if(!country.isEmpty()&&!country.equals(s.country))return false;
        if(!region.isEmpty()&&!region.equals(s.state))return false;
        return nearby==null||(s.hasGeo()&&GeoGlobe.distance(nearby,s)<=35);
    }
    private boolean baseVisible(Station s){return !isTrashed(s)&&(!onlyFavorites||favorites.contains(s.id));}
    private void chooseGenre(){
        ArrayList<String> labels=new ArrayList<>();ArrayList<Integer> ids=new ArrayList<>();
        for(int i=0;i<genres.length;i++){
            int n=0;for(Station s:all)if(baseVisible(s)&&matchesGeo(s)&&matchesGenre(s,i))n++;
            if(i==0||n>0||i==genre){labels.add((i==0?tr("All genres","Все жанры"):genres[i])+"  ("+n+")");ids.add(i);}
        }
        new AlertDialog.Builder(this).setTitle(tr("Genres in selected area","Жанры в выбранной области")).setSingleChoiceItems(labels.toArray(new String[0]),ids.indexOf(genre),(d,n)->{genre=ids.get(n);d.dismiss();rebuild();}).setNegativeButton(android.R.string.cancel,null).show();
    }
    private List<Station> geographicCandidates(){
        ArrayList<Station> items=new ArrayList<>();
        for(Station s:all)if(baseVisible(s)&&matchesGenre(s,genre))items.add(s);return items;
    }
    private void setGeo(String c,String r,Station local){
        country=c;region=r;nearby=local;rebuild();
    }
    private void chooseCountry(){
        List<Station> items=geographicCandidates();
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setBackgroundColor(skin.bg);
        TextView hint=txt(tr("Drag to rotate · pinch to zoom · tap a station","Вращай · масштабируй двумя пальцами · нажми точку"),12,skin.muted);hint.setPadding(dp(12),dp(8),dp(12),dp(4));content.addView(hint);
        final AlertDialog[] holder=new AlertDialog[1];
        GeoGlobe globe=new GeoGlobe(this,skin,items,nearby!=null?nearby:selected,s->{holder[0].dismiss();choosePoint(s,items);});
        int h=Math.min(dp(360),getResources().getDisplayMetrics().heightPixels/2);
        content.addView(globe,new LinearLayout.LayoutParams(-1,Math.max(dp(120),h)));
        int geoCount=0;for(Station s:items)if(s.hasGeo())geoCount++;
        TextView count=txt(geoCount+" / "+items.size()+" "+tr("with coordinates","с координатами"),12,skin.muted);count.setPadding(dp(12),dp(4),dp(12),dp(4));content.addView(count);
        holder[0]=new AlertDialog.Builder(this).setTitle(tr("Radio globe","Радиоглобус")).setView(content)
            .setNeutralButton(tr("Countries / regions","Страны / регионы"),(d,n)->countryList(items))
            .setPositiveButton(tr("Entire world","Весь мир"),(d,n)->setGeo("","",null)).setNegativeButton(android.R.string.cancel,null).create();
        holder[0].show();
    }
    private void countryList(List<Station> items){
        TreeMap<String,Integer> counts=new TreeMap<>();
        for(Station s:items)if(!s.country.isEmpty())counts.put(s.country,counts.getOrDefault(s.country,0)+1);
        ArrayList<String> names=new ArrayList<>(counts.keySet());ArrayList<String> labels=new ArrayList<>();
        for(String c:names)labels.add(c+" ("+counts.get(c)+")");
        new AlertDialog.Builder(this).setTitle(tr("Country","Страна")).setItems(labels.toArray(new String[0]),(d,n)->regionList(names.get(n),items)).setNeutralButton(tr("Entire world","Весь мир"),(d,n)->setGeo("","",null)).show();
    }
    private void regionList(String c,List<Station> items){
        TreeMap<String,Integer> regions=new TreeMap<>();int total=0;
        for(Station s:items)if(c.equals(s.country)){total++;if(!s.state.isEmpty())regions.put(s.state,regions.getOrDefault(s.state,0)+1);}
        ArrayList<String> names=new ArrayList<>(regions.keySet());ArrayList<String> labels=new ArrayList<>();labels.add(tr("Entire country","Вся страна")+" ("+total+")");
        for(String r:names)labels.add(r+" ("+regions.get(r)+")");
        new AlertDialog.Builder(this).setTitle(c).setItems(labels.toArray(new String[0]),(d,n)->setGeo(c,n==0?"":names.get(n-1),null)).show();
    }
    private void choosePoint(Station s,List<Station> items){
        ArrayList<String> labels=new ArrayList<>();ArrayList<Runnable> actions=new ArrayList<>();
        int count=0;for(Station x:items)if(x.hasGeo()&&(s.country.isEmpty()||s.country.equals(x.country))&&GeoGlobe.distance(s,x)<=35)count++;
        labels.add(tr("Stations near this point (35 km)","Станции рядом с точкой (35 км)")+" · "+count);
        actions.add(()->setGeo(s.country,"",s));
        if(!s.country.isEmpty()){
            labels.add(tr("Entire country: ","Вся страна: ")+s.country);actions.add(()->setGeo(s.country,"",null));
            if(!s.state.isEmpty()){labels.add(tr("Region / locality: ","Регион / населённый пункт: ")+s.state);actions.add(()->setGeo(s.country,s.state,null));}
        }
        new AlertDialog.Builder(this).setTitle(s.location().isEmpty()?s.name:s.location()).setItems(labels.toArray(new String[0]),(d,n)->actions.get(n).run()).setNegativeButton(android.R.string.cancel,null).show();
    }
    private void chooseSkin(){
        String[] names=Skin.NAMES.clone();String[] options=Arrays.copyOf(names,names.length+1);options[names.length]=compact?tr("Layout: switch to cards","Вид: карточки"):tr("Layout: switch to Winamp","Вид: компактный Winamp");
        new AlertDialog.Builder(this).setTitle(tr("Skins / layout","Скины / форма")).setItems(options,(d,n)->{
            if(n==names.length)compact=!compact;else skinChoice=n;
            prefs.edit().putInt("skin",skinChoice).putBoolean("compact",compact).apply();rebuild();
        }).show();
    }
    private void start(Station s){
        if(player==null){Toast.makeText(this,tr("Connecting player…","Подключение проигрывателя…"),Toast.LENGTH_SHORT).show();return;}
        if(isTrashed(s))return;
        cancelRecognition();recognizedTrack=null;recognizedStation="";
        selected=s;currentTrack=null;persistStation();applySkin();
        MediaItem.Builder b=new MediaItem.Builder().setMediaId(s.id).setUri(s.url)
            .setMediaMetadata(new MediaMetadata.Builder().setTitle(s.name).build());
        if(s.hls)b.setMimeType(MimeTypes.APPLICATION_M3U8);
        player.setMediaItem(b.build());player.prepare();player.play();updatePlayer();
        clicks.execute(()->Catalog.click(s));
    }
    private void persistStation(){if(selected!=null)prefs.edit().putString("station",selected.data.toString()).apply();}
    private void toggle(){
        if(player==null)return;
        if(player.getCurrentMediaItem()==null||player.getPlayerError()!=null||player.getPlaybackState()==Player.STATE_ENDED){
            if(selected!=null&&!isTrashed(selected))start(selected);else if(!shown.isEmpty())start(shown.get(0));return;
        }
        if(player.getPlayWhenReady())player.pause();else {if(player.getPlaybackState()==Player.STATE_IDLE)player.prepare();player.play();}
        updatePlayer();
    }
    private void step(int direction){
        if(shown.isEmpty())return;int n=-1;
        if(selected!=null)for(int i=0;i<shown.size();i++)if(shown.get(i).id.equals(selected.id)){n=i;break;}
        start(shown.get(n<0?(direction>0?0:shown.size()-1):Math.floorMod(n+direction,shown.size())));
    }
    private void favorite(){if(selected!=null){toggleFavorite(selected);updatePlayer();}}
    private void toggleFavorite(Station s){
        if(!favorites.add(s.id))favorites.remove(s.id);
        prefs.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();filter();
    }
    private void updatePlayer(){
        if(stationName==null)return;
        stationName.setText(selected==null?tr("Pick a station ♡","Выбери станцию ♡"):selected.name);
        stationDetails.setText(selected==null?tr("Alternative music from around the world","Альтернативная музыка со всего мира"):selected.details());
        map.update(skin,selected);
        fav.setText(selected!=null&&favorites.contains(selected.id)?"♥":"♡");
        boolean active=player!=null&&player.getPlayWhenReady()&&player.getPlayerError()==null&&player.getPlaybackState()!=Player.STATE_ENDED;
        play.setText(active?"Ⅱ":"▶");
        currentTrack=null;
        if(player!=null&&selected!=null&&player.getCurrentMediaItem()!=null&&selected.id.equals(player.getCurrentMediaItem().mediaId)&&player.getPlayerError()==null)
            currentTrack=Track.from(player.getMediaMetadata(),selected);
        boolean recognized=false;
        if(currentTrack==null&&selected!=null&&selected.id.equals(recognizedStation)&&recognizedTrack!=null){
            currentTrack=recognizedTrack;recognized=true;
        }
        track.setText(currentTrack==null?tr("♪  Track not supplied","♪  Станция не передаёт трек"):(recognized?tr("Last recognized: ","Распознано ранее: "):"♪  ")+currentTrack.display());
        if(recognizeButton!=null){
            recognizeButton.setText(recognizing?"…":"♫?");
            boolean enabled=!recognizing&&player!=null&&player.isPlaying()&&selected!=null;
            recognizeButton.setEnabled(enabled);recognizeButton.setAlpha(enabled?1f:.45f);
        }
        trackHeart.setText(currentTrack!=null&&savedTracks.containsKey(currentTrack.key())?"♥":"♡");
        trackHeart.setEnabled(currentTrack!=null);trackHeart.setAlpha(currentTrack==null?.35f:1f);
        if(player==null)status.setText(tr("Connecting…","Подключение…"));
        else if(player.getPlayerError()!=null)status.setText(tr("Stream unavailable · tap ▶ to retry","Поток недоступен · ▶ повторить"));
        else if(active&&player.getPlaybackState()==Player.STATE_BUFFERING)status.setText(tr("BUFFERING…","БУФЕРИЗАЦИЯ…"));
        else if(player.isPlaying())status.setText("●  LIVE");
        else status.setText(tr("Stopped","Остановлено"));
        if(adapter!=null)adapter.notifyDataSetChanged();
    }
    private void loadCollections(){
        try{
            org.json.JSONArray a=new org.json.JSONArray(prefs.getString("trash","[]"));
            for(int i=0;i<a.length();i++){Station s=new Station(a.getJSONObject(i));if(s.valid())trash.put(s.id,s);}
        }catch(Exception ignored){}
        try{
            org.json.JSONArray a=new org.json.JSONArray(prefs.getString("tracks","[]"));
            for(int i=0;i<a.length();i++){Track t=Track.read(a.getJSONObject(i));if(!t.title.isEmpty())savedTracks.put(t.key(),t);}
        }catch(Exception ignored){}
    }
    private boolean isTrashed(Station s){
        if(trash.containsKey(s.id))return true;
        for(Station removed:trash.values())if(removed.url.equals(s.url))return true;
        return false;
    }
    private void persistTrash(){org.json.JSONArray a=new org.json.JSONArray();for(Station s:trash.values())a.put(s.data);prefs.edit().putString("trash",a.toString()).apply();}
    private void persistTracks(){org.json.JSONArray a=new org.json.JSONArray();for(Track t:savedTracks.values())a.put(t.json());prefs.edit().putString("tracks",a.toString()).apply();}
    private void libraryMenu(){
        String[] items={tr("Favorite tracks","Избранные треки")+" ("+savedTracks.size()+")",tr("Trash","Корзина")+" ("+trash.size()+")",tr("Spectrum / sound EQ","Визуализация / эквалайзер"),tr("Song recognition settings","Настройки распознавания")};
        new AlertDialog.Builder(this).setTitle("Radio2007 ♡").setItems(items,(d,n)->{if(n==0)trackLibrary();else if(n==1)trashLibrary();else if(n==2)chooseSpectrum();else recognitionMenu();}).show();
    }
    private void stationMenu(Station s){
        String[] items={favorites.contains(s.id)?tr("Remove from favorites","Убрать из избранного"):tr("Add to favorites","В избранное"),tr("Move to trash","В корзину")};
        new AlertDialog.Builder(this).setTitle(s.name).setItems(items,(d,n)->{if(n==0){toggleFavorite(s);updatePlayer();}else removeStation(s);}).show();
    }
    private void removeStation(Station s){
        trash.put(s.id,s);persistTrash();
        if(selected!=null&&isTrashed(selected)){
            cancelRecognition();recognizedTrack=null;recognizedStation="";
            selected=null;currentTrack=null;prefs.edit().remove("station").apply();
            if(player!=null){player.stop();player.clearMediaItems();}
            applySkin();
        }
        filter();updatePlayer();
        Toast.makeText(this,tr("Moved to trash · restore from ⋮","В корзине · восстановление через ⋮"),Toast.LENGTH_SHORT).show();
    }
    private void trashLibrary(){
        ArrayList<Station> items=new ArrayList<>(trash.values());
        if(items.isEmpty()){new AlertDialog.Builder(this).setTitle(tr("Trash","Корзина")).setMessage(tr("Empty","Пусто")).setPositiveButton(android.R.string.ok,null).show();return;}
        String[] labels=new String[items.size()];for(int i=0;i<items.size();i++)labels[i]=items.get(i).name+" · "+items.get(i).location();
        new AlertDialog.Builder(this).setTitle(tr("Trash · tap to restore","Корзина · нажми для восстановления")).setItems(labels,(d,n)->{trash.remove(items.get(n).id);persistTrash();filter();trashLibrary();})
            .setNeutralButton(tr("Restore all","Восстановить все"),(d,n)->{trash.clear();persistTrash();filter();})
            .setNegativeButton(android.R.string.cancel,null).show();
    }
    private void recognitionSettings(boolean startAfter){
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),dp(8),dp(20),dp(4));
        TextView info=new TextView(this);
        info.setText(tr("AudD recognizes a 10-second audio clip sent over HTTPS only when you tap ♫?. No microphone is used. Your own API key is required; requests may be billed by AudD. The key stays on this device.","AudD распознаёт 10-секундный фрагмент, отправленный по HTTPS только при нажатии ♫?. Микрофон не используется. Нужен личный API-токен; сервис может тарифицировать запросы. Ключ хранится только на этом устройстве."));
        form.addView(info);
        EditText token=new EditText(this);token.setSingleLine(true);token.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setHint("AudD API token");token.setText(RecognitionClient.token(this));form.addView(token);
        TextView link=new TextView(this);link.setText("dashboard.audd.io");link.setPadding(0,dp(12),0,dp(12));
        link.setTextColor(skin.accent);link.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://dashboard.audd.io/")));}catch(Exception ignored){}});form.addView(link);
        new AlertDialog.Builder(this).setTitle(tr("Song recognition","Распознавание трека")).setView(form)
            .setPositiveButton(tr("Save","Сохранить"),(d,n)->{
                try{
                    RecognitionClient.setToken(this,token.getText().toString());
                    if(startAfter&&!RecognitionClient.token(this).isEmpty())recognizeAudD();
                }catch(Exception e){Toast.makeText(this,tr("Could not save token","Не удалось сохранить токен"),Toast.LENGTH_LONG).show();}
            }).setNegativeButton(android.R.string.cancel,null).show();
    }
    private void cancelRecognition(){
        recognitionGeneration++;recognizing=false;
        if(captureSource!=null&&captureRequest!=null)captureSource.cancel(captureRequest);
        captureSource=null;captureRequest=null;
    }
    private void recognizeSong(){
        if(recognizing)return;
        int choice=prefs.getInt("recognition_method",-1);
        if(choice==0)launchShazam();else if(choice==1)recognizeAudD();else recognitionChooser(true);
    }
    private void recognitionMenu(){
        String[] options={tr("Recognition method","Способ распознавания"),tr("AudD API token","API-токен AudD"),tr("Import song text / Shazam link","Импорт трека / ссылки Shazam")};
        new AlertDialog.Builder(this).setTitle(tr("Song recognition","Распознавание трека")).setItems(options,(d,n)->{
            if(n==0)recognitionChooser(false);
            else if(n==1)recognitionSettings(false);
            else pasteSharedSong();
        }).show();
    }
    private void recognitionChooser(boolean run){
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),dp(10),dp(20),dp(8));
        RadioGroup group=new RadioGroup(this);group.setOrientation(RadioGroup.VERTICAL);
        RadioButton shazam=new RadioButton(this);shazam.setId(View.generateViewId());shazam.setText(tr("Shazam · installed app","Shazam · установленное приложение"));
        RadioButton audd=new RadioButton(this);audd.setId(View.generateViewId());audd.setText(tr("AudD · built-in, API token","AudD · встроенное, API-токен"));
        group.addView(shazam);group.addView(audd);form.addView(group);
        group.check(prefs.getInt("recognition_method",-1)==1?audd.getId():shazam.getId());
        TextView hint=new TextView(this);hint.setText(tr("Shazam opens while the radio keeps playing. Tap its recognition button, then Share → Radio2007 to import the song.","Shazam откроется, а радио продолжит играть. Нажми кнопку распознавания в Shazam, затем «Поделиться» → Radio2007 для импорта песни."));form.addView(hint);
        CheckBox remember=new CheckBox(this);remember.setText(tr("Remember choice","Запомнить выбор"));remember.setChecked(true);form.addView(remember);
        new AlertDialog.Builder(this).setTitle(tr("Recognition method","Способ распознавания")).setView(form)
            .setPositiveButton(run?tr("Continue","Продолжить"):tr("Save","Сохранить"),(d,n)->{
                int choice=group.getCheckedRadioButtonId()==audd.getId()?1:0;
                prefs.edit().putInt("recognition_method",remember.isChecked()?choice:-1).apply();
                if(run){if(choice==0)launchShazam();else recognizeAudD();}
            }).setNegativeButton(android.R.string.cancel,null).show();
    }
    private void launchShazam(){
        Intent launch=getPackageManager().getLaunchIntentForPackage("com.shazam.android");
        if(launch==null)launch=getPackageManager().getLaunchIntentForPackage("com.shazam.android.lite");
        if(launch!=null){
            try{
                Toast.makeText(this,tr("Tap Shazam, then Share → Radio2007","Нажми Shazam, затем «Поделиться» → Radio2007"),Toast.LENGTH_LONG).show();
                startActivity(launch);return;
            }catch(ActivityNotFoundException|SecurityException ignored){}
        }
        new AlertDialog.Builder(this).setTitle("Shazam")
            .setMessage(tr("Shazam is not installed or cannot be opened. Install it or use AudD.","Shazam не установлен или не открывается. Установи его или используй AudD."))
            .setPositiveButton(tr("Install","Установить"),(d,n)->{
                try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id=com.shazam.android")));}
                catch(ActivityNotFoundException e){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=com.shazam.android")));}catch(ActivityNotFoundException ignored){}}
            }).setNeutralButton("AudD",(d,n)->recognizeAudD()).setNegativeButton(android.R.string.cancel,null).show();
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);handleShare(intent);
    }
    private void handleShare(Intent intent){
        if(intent==null||!Intent.ACTION_SEND.equals(intent.getAction()))return;
        CharSequence text=intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        CharSequence subject=intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT);
        String raw=text==null?"":text.toString(), heading=subject==null?"":subject.toString();
        setIntent(new Intent(this,MainActivity.class).setAction(Intent.ACTION_MAIN));
        if(raw.isEmpty()&&heading.isEmpty())return;
        root.post(()->{if(!isFinishing()&&!isDestroyed())importSong(raw,heading);});
    }
    private void pasteSharedSong(){
        EditText text=new EditText(this);text.setHint(tr("Paste the song text or Shazam link","Вставь текст трека или ссылку Shazam"));
        text.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        new AlertDialog.Builder(this).setTitle(tr("Import song","Импорт трека")).setView(text)
            .setPositiveButton(tr("Continue","Продолжить"),(d,n)->importSong(text.getText().toString(),""))
            .setNegativeButton(android.R.string.cancel,null).show();
    }
    private void importSong(String raw,String heading){
        ShazamShare.Parsed parsed=ShazamShare.parse(raw,heading);
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),dp(8),dp(20),dp(8));
        TextView status=new TextView(this);status.setText(tr("Check the artist and song before saving.","Проверь исполнителя и название перед сохранением."));form.addView(status);
        EditText artist=new EditText(this);artist.setSingleLine(true);artist.setHint(tr("Artist","Исполнитель"));artist.setText(parsed.artist);form.addView(artist);
        EditText title=new EditText(this);title.setSingleLine(true);title.setHint(tr("Song title","Название трека"));title.setText(parsed.title);form.addView(title);
        if(!parsed.link.isEmpty()){
            TextView link=new TextView(this);link.setText(parsed.link);link.setTextColor(skin.accent);link.setMaxLines(2);
            link.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(parsed.link)));}catch(ActivityNotFoundException ignored){}});form.addView(link);
        }
        if(!raw.trim().isEmpty()){
            TextView original=new TextView(this);original.setText(raw.length()>600?raw.substring(0,600)+"…":raw);original.setTextSize(11);original.setMaxLines(4);form.addView(original);
        }
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr("Import song","Импорт трека")).setView(form)
            .setPositiveButton(tr("♡ Save","♡ Сохранить"),null).setNegativeButton(android.R.string.cancel,null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String song=title.getText().toString().trim();if(song.isEmpty()){title.setError(tr("Enter song title","Укажи название трека"));return;}
            Track t=new Track(artist.getText().toString(),song,parsed.link.isEmpty()?tr("Imported","Импорт"): "Shazam");
            savedTracks.put(t.key(),t);persistTracks();updatePlayer();dialog.dismiss();
            Toast.makeText(this,tr("Saved to favorite tracks","Трек сохранён в избранное"),Toast.LENGTH_SHORT).show();
        });
        if(!parsed.link.isEmpty()&&(parsed.artist.isEmpty()||parsed.title.isEmpty())){
            status.setText(tr("Looking up Shazam song details…","Получаю данные трека из Shazam…"));
            shareIo.execute(()->{
                ShazamShare.Parsed details=ShazamShare.lookup(parsed.link);
                runOnUiThread(()->{
                    if(isDestroyed()||!dialog.isShowing())return;
                    if(details!=null){
                        if(artist.getText().toString().trim().isEmpty())artist.setText(details.artist);
                        if(title.getText().toString().trim().isEmpty())title.setText(details.title);
                    }
                    status.setText(tr("Check the fields; fill in missing details if needed.","Проверь поля; при необходимости дополни вручную."));
                });
            });
        }
    }
    private void recognizeAudD(){
        if(recognizing||player==null||!player.isPlaying()||selected==null)return;
        String token=RecognitionClient.token(this);
        if(token.isEmpty()){recognitionSettings(true);return;}
        RecognitionCapture source=RadioService.capture();
        if(source==null){Toast.makeText(this,tr("Player not ready","Проигрыватель не готов"),Toast.LENGTH_SHORT).show();return;}
        final Station station=selected;
        final long generation=++recognitionGeneration;
        final java.util.concurrent.CompletableFuture<byte[]> clip=source.begin();
        captureSource=source;captureRequest=clip;recognizing=true;updatePlayer();
        Toast.makeText(this,tr("Listening to the radio stream…","Анализируем звук радиостанции…"),Toast.LENGTH_SHORT).show();
        recognitionIo.execute(()->{
            Track found=null;String error=null;
            try{
                byte[] audio=clip.get(25,java.util.concurrent.TimeUnit.SECONDS);
                if(clip.isCancelled())return;
                found=RecognitionClient.recognize(token,audio,station.name);
            }catch(java.util.concurrent.CancellationException e){error=tr("Recognition canceled","Распознавание отменено");}
            catch(java.util.concurrent.TimeoutException e){error=tr("Not enough playing audio. Try again.","Недостаточно звука. Попробуй ещё раз.");}
            catch(RecognitionClient.ApiError e){error=tr("AudD rejected the request. Check the key and available requests (code ","AudD отклонил запрос. Проверь токен и лимит запросов (код ")+e.code+")";}
            catch(Exception e){error=tr("Recognition failed. Check network and playback.","Не удалось распознать. Проверь сеть и воспроизведение.");}
            finally{source.cancel(clip);}
            final Track result=found;final String message=error;
            runOnUiThread(()->{
                if(isDestroyed()||generation!=recognitionGeneration)return;
                recognizing=false;captureSource=null;captureRequest=null;
                if(result!=null&&selected!=null&&selected.id.equals(station.id)){recognizedTrack=result;recognizedStation=station.id;}
                updatePlayer();
                if(isFinishing()||!resumed)return;
                if(message!=null){new AlertDialog.Builder(this).setTitle(tr("Recognition","Распознавание")).setMessage(message).setPositiveButton(android.R.string.ok,null).show();return;}
                if(result==null){new AlertDialog.Builder(this).setTitle(tr("No match","Трек не найден")).setMessage(tr("Try another part of the song. Rare tracks may not be in the database.","Попробуй другой фрагмент. Редких треков может не быть в базе.")).setPositiveButton(android.R.string.ok,null).show();return;}
                new AlertDialog.Builder(this).setTitle(tr("Track recognized","Трек распознан")).setMessage(result.display()+"\n"+station.name)
                    .setPositiveButton(tr("♡ Save","♡ Сохранить"),(d,n)->{savedTracks.put(result.key(),result);persistTracks();updatePlayer();})
                    .setNeutralButton(tr("Find","Найти"),(d,n)->trackActions(result))
                    .setNegativeButton(android.R.string.cancel,null).show();
            });
        });
    }
    private void saveCurrentTrack(){
        if(currentTrack==null)return;
        if(savedTracks.containsKey(currentTrack.key()))savedTracks.remove(currentTrack.key());else savedTracks.put(currentTrack.key(),currentTrack);
        persistTracks();updatePlayer();
    }
    private void trackLibrary(){
        ArrayList<Track> items=new ArrayList<>(savedTracks.values());Collections.reverse(items);
        if(items.isEmpty()){new AlertDialog.Builder(this).setTitle(tr("Favorite tracks","Избранные треки")).setMessage(tr("Tap ♡ next to a playing track to save it","Нажми ♡ рядом с названием трека")).setPositiveButton(android.R.string.ok,null).show();return;}
        String[] labels=new String[items.size()];for(int i=0;i<items.size();i++)labels[i]=items.get(i).display()+"\n"+items.get(i).station;
        new AlertDialog.Builder(this).setTitle(tr("Favorite tracks","Избранные треки")).setItems(labels,(d,n)->trackActions(items.get(n))).setNegativeButton(android.R.string.cancel,null).show();
    }
    private void trackActions(Track t){
        String[] labels={"Spotify","YouTube Music","Apple Music","Deezer","Яндекс Музыка",tr("Copy artist and title","Копировать исполнителя и трек"),savedTracks.containsKey(t.key())?tr("Remove favorite","Убрать из избранного"):tr("Save favorite","В избранное")};
        new AlertDialog.Builder(this).setTitle(t.display()).setItems(labels,(d,n)->{
            String q=Uri.encode(t.query());
            String[] urls={"https://open.spotify.com/search/","https://music.youtube.com/search?q=","https://music.apple.com/search?term=","https://www.deezer.com/search/","https://music.yandex.ru/search?text="};
            if(n<5){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(urls[n]+q)));}catch(Exception ignored){Toast.makeText(this,tr("No browser available","Нет браузера"),Toast.LENGTH_SHORT).show();}}
            else if(n==5){android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(cb!=null)cb.setPrimaryClip(ClipData.newPlainText("Track",t.display()));}
            else {if(savedTracks.containsKey(t.key()))savedTracks.remove(t.key());else savedTracks.put(t.key(),t);persistTracks();updatePlayer();}
        }).show();
    }
    private void chooseSpectrum(){
        String[] labels=ru?new String[]{"Выключено","Столбики","LED-полоски","Осциллограмма","Зеркальный спектр","Настройки звука"}:new String[]{"Off","Bars","LED","Waveform","Mirror","Sound EQ presets"};
        new AlertDialog.Builder(this).setTitle(tr("Visualization","Визуализация")).setSingleChoiceItems(labels,spectrumMode,(d,n)->{
            d.dismiss();if(n==5){chooseAudioEq();return;}
            if(n!=0&&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                final int requested=n;
                new AlertDialog.Builder(this).setTitle(tr("Audio visualization permission","Разрешение для визуализации")).setMessage(tr("Android requires audio recording permission for its playback spectrum API. Radio2007 uses the player audio session, not the microphone.","Android требует разрешение на запись звука для API спектра. Radio2007 анализирует аудиосессию проигрывателя, а не микрофон.")).setPositiveButton(android.R.string.ok,(x,y)->{spectrumMode=requested;requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},71);}).setNegativeButton(android.R.string.cancel,null).show();
                return;
            }
            spectrumMode=n;prefs.edit().putInt("spectrum",n).apply();rebuild();
        }).setNegativeButton(android.R.string.cancel,null).show();
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==71){if(results.length==0||results[0]!=android.content.pm.PackageManager.PERMISSION_GRANTED)spectrumMode=0;prefs.edit().putInt("spectrum",spectrumMode).apply();rebuild();}
    }
    private void chooseAudioEq(){
        String[] presets=RadioService.presets();
        if(presets.length==0){new AlertDialog.Builder(this).setTitle(tr("Sound EQ","Эквалайзер звука")).setMessage(tr("Start a station first. EQ availability depends on the device.","Сначала включи станцию. Доступность эквалайзера зависит от устройства.")).setPositiveButton(android.R.string.ok,null).show();return;}
        String[] labels=new String[presets.length+1];labels[0]=tr("Off","Выключено");System.arraycopy(presets,0,labels,1,presets.length);
        int current=Math.max(0,Math.min(labels.length-1,prefs.getInt("audio_eq",-1)+1));
        new AlertDialog.Builder(this).setTitle(tr("Sound EQ presets","Пресеты эквалайзера")).setSingleChoiceItems(labels,current,(d,n)->{prefs.edit().putInt("audio_eq",n-1).apply();RadioService.setPreset(n-1);d.dismiss();}).setNegativeButton(android.R.string.cancel,null).show();
    }
    @Override protected void onResume(){super.onResume();resumed=true;if(spectrum!=null)spectrum.active(spectrumMode!=0);}
    @Override protected void onPause(){resumed=false;if(spectrum!=null)spectrum.active(false);super.onPause();}
    private void details(){
        if(selected==null)return;Station s=selected;
        AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle(s.name)
            .setMessage(s.details()+"\n\n"+tr("Genres: ","Жанры: ")+s.tags+"\n"+tr("Language: ","Язык: ")+s.language+"\n"+tr("Coordinates: ","Координаты: ")+(s.hasGeo()?s.lat+", "+s.lon:tr("not provided","не указаны"))+"\n\n"+s.homepage)
            .setPositiveButton(android.R.string.ok,null)
            .setNegativeButton(tr("Trash","В корзину"),(x,y)->removeStation(s));
        if(s.homepage.startsWith("https://")||s.homepage.startsWith("http://"))d.setNeutralButton(tr("Website","Сайт"),(x,y)->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(s.homepage)));}catch(Exception ignored){}});
        d.show();
    }
    private class StationAdapter extends BaseAdapter {
        public int getCount(){return shown.size();}
        public Object getItem(int i){return shown.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View recycled,android.view.ViewGroup parent){
            Station s=shown.get(i);
            LinearLayout row=new LinearLayout(MainActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(8),dp(5),dp(8),dp(5));
            boolean current=selected!=null&&s.id.equals(selected.id);row.setBackgroundColor(current?skin.edge:skin.bg);
            TextView mark=txt(favorites.contains(s.id)?"♥":current?"▶":"♪",18,skin.accent);row.addView(mark,new LinearLayout.LayoutParams(dp(30),-2));
            LinearLayout data=new LinearLayout(MainActivity.this);data.setOrientation(LinearLayout.VERTICAL);
            TextView name=txt(s.name,compact?13:16,skin.ink);name.setMaxLines(2);name.setTypeface(Typeface.DEFAULT,Typeface.BOLD);data.addView(name);
            TextView detail=txt(s.details(),11,skin.muted);detail.setMaxLines(1);data.addView(detail);
            row.addView(data,new LinearLayout.LayoutParams(0,-2,1));
            TextView more=button("⋮",v->stationMenu(s));more.setContentDescription(tr("Station options","Действия со станцией"));more.setFocusable(false);row.addView(more);
            row.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            return row;
        }
    }
    @Override protected void onDestroy(){
        cancelRecognition();recognitionIo.shutdownNow();shareIo.shutdownNow();
        if(future!=null)MediaController.releaseFuture(future);
        io.shutdownNow();clicks.shutdownNow();super.onDestroy();
    }
}
