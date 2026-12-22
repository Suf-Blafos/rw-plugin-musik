package net.risingworld.api.objects;
import java.util.*; import net.risingworld.api.utils.*; import net.risingworld.api.callbacks.Callback; import net.risingworld.api.assets.*; import net.risingworld.api.sounds.Sound;
import net.risingworld.api.worldelements.GameObject; import net.risingworld.api.ui.*; import net.risingworld.api.events.player.ui.*;
public class Player { public int id; public String uid, name, lang="de"; public boolean admin; public Vector3f pos = new Vector3f(0,0,0), view = new Vector3f(0,0,1);
 public Set<GameObject> objects = new LinkedHashSet<>(); public List<Sound> sounds = new ArrayList<>(); public List<String> msgs = new ArrayList<>(); public boolean gameMusic = true;
 public List<UIElement> ui = new ArrayList<>(); public Callback<Integer> radialCb, boxCb; public String[] radialLabels, radialTips; public Callback<PlayerSelectFileEvent> fileCb; public Set<Key> keys = new HashSet<>(); public boolean listen; public Vector3f rayHit, rayNormal;
 public void raycast(float dist, int mask, boolean trig, Callback<RaycastResult> cb){ cb.onCall(rayHit==null? null : new RaycastResult(rayHit, rayNormal)); }
 public Player(int id, String uid, String name, boolean admin){ this.id=id; this.uid=uid; this.name=name; this.admin=admin; }
 public int ping = 80; public int getPing(){ return ping; } public int getDbID(){ return id; } public int getID(){ return id + 100; } /* im Multiplayer verschieden */ public String getUID(){ return uid; } public String getName(){ return name; } public boolean isAdmin(){ return admin; } public String getLanguage(){ return lang; }
 public Vector3f getPosition(){ return new Vector3f(pos.x,pos.y,pos.z); } public Vector3f getViewDirection(){ return new Vector3f(view.x,view.y,view.z); } public boolean isConnected(){ return true; }
 public void sendTextMessage(String m){ msgs.add(m); } public void showStatusMessage(String m, int d){ msgs.add("[status] "+m); }
 public void addGameObject(GameObject g){ if (!objects.add(g)) throw new IllegalStateException("Objekt doppelt hinzugefuegt"); } public void removeGameObject(GameObject g){ objects.remove(g); }
 public void addUIElement(UIElement e){ ui.add(e); } public void removeUIElement(UIElement e){ ui.remove(e); } public void setMouseCursorVisible(boolean b){}
 public void registerKeys(Key... k){ keys.addAll(Arrays.asList(k)); } public void unregisterKeys(Key... k){ keys.removeAll(Arrays.asList(k)); } public void setListenForKeyInput(boolean b){ listen=b; }
 public void disableClientsideInput(String... a){ keysBlocked++; } public void enableClientsideInput(String... a){ keysBlocked=0; } public int keysBlocked=0; public void disableClientsideKeys(net.risingworld.api.utils.Key... k){ keysBlocked++; } public void enableClientsideKeys(){ keysBlocked=0; }
 public Sound playSound(SoundAsset a, boolean loop, float vol, float pitch, Vector3f pos){ Sound s = new Sound(this, a, vol, 0, 0); s.twoD = pos == null; if (!loop) sounds.add(s); return s; }
 public Sound playSound(SoundAsset a, boolean loop, float vol, float pitch, float min, float max, Vector3f pos){ Sound s = new Sound(this, a, vol, min, max); sounds.add(s); return s; }
 public void enableGameMusic(){ gameMusic=true; } public void disableGameMusic(){ gameMusic=false; }
 public void showRadialMenu(TextureAsset[] ic, int[] col, String[] d, String[] t, String[] o, int[] sc, boolean close, Callback<Integer> cb){ radialLabels=d; radialTips=t; radialCb=cb; if (ic.length!=d.length) throw new IllegalArgumentException(); for (TextureAsset x: ic) if (x==null) throw new IllegalArgumentException("Symbol null"); if (d.length>15) throw new IllegalArgumentException(">15"); }
 public void hideRadialMenu(boolean b){ radialLabels=null; radialCb=null; }
 public void showMessageBox(MessageBoxButtons b, String title, String text, int to, Callback<Integer> cb){ boxCb=cb; msgs.add("[box] "+title); }
 public void showFileBrowser(String t, String[] ext, long max, Callback<PlayerSelectFileEvent> cb){ fileCb=cb; } }