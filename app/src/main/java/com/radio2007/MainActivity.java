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
        try{Station s=new Station(new JSONObject(prefs.getString("station","{}")));if(s.valid())selected=s;}catch(Exception ignored){}
        catalog=new Catalog(this);
        build();
        connect();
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
        for(Station s:all)if(s.id.equals(m.mediaId)){selected=s;persistStation();applySkin();return;}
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
        playerPanel.addView(map,new LinearLayout.LayoutParams(-1,dp(compact?70:wide?80:118)));
        stationName=txt("",compact?18:22,skin.ink);stationName.setTypeface(Typeface.DEFAULT,Typeface.BOLD);stationName.setMaxLines(2);
        playerPanel.addView(stationName);
        stationDetails=txt("",12,skin.muted);stationDetails.setMaxLines(2);playerPanel.addView(stationDetails);
        track=txt("",14,skin.accent);track.setMaxLines(2);playerPanel.addView(track);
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
        filters.addView(button(country.isEmpty()?tr("World","Мир"):country,v->chooseCountry()),new LinearLayout.LayoutParams(0,dp(40),1));
        filters.addView(button(onlyFavorites?"♥":"♡",v->{onlyFavorites=!onlyFavorites;rebuild();}));
        browser.addView(filters);
        count=txt("",11,skin.muted);count.setMaxLines(2);browser.addView(count);
        list=new ListView(this);list.setDivider(new android.graphics.drawable.ColorDrawable(skin.edge));list.setDividerHeight(dp(1));
        list.setCacheColorHint(Color.TRANSPARENT);adapter=new StationAdapter();list.setAdapter(adapter);
        list.setOnItemClickListener((parent,view,position,id)->{if(position<shown.size())start(shown.get(position));});
        list.setOnItemLongClickListener((parent,view,position,id)->{if(position<shown.size()){toggleFavorite(shown.get(position));updatePlayer();}return true;});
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
            if(onlyFavorites&&!favorites.contains(s.id))continue;
            if(genre!=0&&!genres[genre].equals(s.genre())&&!(genre==3&&s.genre().equals("Black metal")))continue;
            if(!country.isEmpty()&&!country.equals(s.country))continue;
            if(!q.isEmpty()&&!(s.name+" "+s.tags+" "+s.location()).toLowerCase(Locale.ROOT).contains(q))continue;
            shown.add(s);
        }
        if(adapter!=null)adapter.notifyDataSetChanged();updateCount();
    }
    private void updateCount(){if(count!=null)count.setText(shown.size()+" / "+all.size()+"  •  "+catalogStatus);}
    private void chooseGenre(){String[] names=genres.clone();names[0]=tr("All genres","Все жанры");
        new AlertDialog.Builder(this).setTitle(tr("Genres","Жанры")).setSingleChoiceItems(names,genre,(d,n)->{genre=n;d.dismiss();rebuild();}).setNegativeButton(android.R.string.cancel,null).show();}
    private void chooseCountry(){
        TreeSet<String> countries=new TreeSet<>();for(Station s:all)if(!s.country.isEmpty())countries.add(s.country);
        ArrayList<String> names=new ArrayList<>();names.add(tr("All countries","Все страны"));names.addAll(countries);
        new AlertDialog.Builder(this).setTitle(tr("Country","Страна")).setItems(names.toArray(new String[0]),(d,n)->{country=n==0?"":names.get(n);rebuild();}).show();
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
        selected=s;persistStation();applySkin();
        MediaItem.Builder b=new MediaItem.Builder().setMediaId(s.id).setUri(s.url)
            .setMediaMetadata(new MediaMetadata.Builder().setTitle(s.name).setArtist(s.location()).build());
        if(s.hls)b.setMimeType(MimeTypes.APPLICATION_M3U8);
        player.setMediaItem(b.build());player.prepare();player.play();updatePlayer();
        clicks.execute(()->Catalog.click(s));
    }
    private void persistStation(){if(selected!=null)prefs.edit().putString("station",selected.data.toString()).apply();}
    private void toggle(){
        if(player==null)return;
        if(player.getCurrentMediaItem()==null||player.getPlayerError()!=null||player.getPlaybackState()==Player.STATE_ENDED){
            if(selected!=null)start(selected);else if(!shown.isEmpty())start(shown.get(0));return;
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
        String title="";
        if(player!=null&&player.getCurrentMediaItem()!=null){
            MediaMetadata metadata=player.getMediaMetadata();
            if(metadata.title!=null)title=metadata.title.toString();
            if(selected!=null&&title.equals(selected.name))title="";
        }
        track.setText(title.isEmpty()?tr("♪  On air / track info","♪  В эфире / информация о треке"): "♪  "+title);
        if(player==null)status.setText(tr("Connecting…","Подключение…"));
        else if(player.getPlayerError()!=null)status.setText(tr("Stream unavailable · tap ▶ to retry","Поток недоступен · ▶ повторить"));
        else if(active&&player.getPlaybackState()==Player.STATE_BUFFERING)status.setText(tr("BUFFERING…","БУФЕРИЗАЦИЯ…"));
        else if(player.isPlaying())status.setText("●  LIVE");
        else status.setText(tr("Stopped","Остановлено"));
        if(adapter!=null)adapter.notifyDataSetChanged();
    }
    private void details(){
        if(selected==null)return;Station s=selected;
        AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle(s.name)
            .setMessage(s.details()+"\n\n"+tr("Genres: ","Жанры: ")+s.tags+"\n"+tr("Language: ","Язык: ")+s.language+"\n"+tr("Coordinates: ","Координаты: ")+(s.hasGeo()?s.lat+", "+s.lon:tr("not provided","не указаны"))+"\n\n"+s.homepage)
            .setPositiveButton(android.R.string.ok,null);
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
            row.addView(data,new LinearLayout.LayoutParams(0,-2,1));return row;
        }
    }
    @Override protected void onDestroy(){
        if(future!=null)MediaController.releaseFuture(future);
        io.shutdownNow();clicks.shutdownNow();super.onDestroy();
    }
}
