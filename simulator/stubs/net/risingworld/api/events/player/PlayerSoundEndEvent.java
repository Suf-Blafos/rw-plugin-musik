package net.risingworld.api.events.player; import net.risingworld.api.objects.Player; import net.risingworld.api.sounds.Sound;
public class PlayerSoundEndEvent extends PlayerEvent { public enum Reason { Finished, Stopped, Failed } Sound s; Reason r; public PlayerSoundEndEvent(Player p, Sound s, Reason r){ this.p=p; this.s=s; this.r=r; }
 public Sound getSound(){ return s; } public int getSoundID(){ return s.getID(); } public boolean isGameSound(){ return false; } public Reason getReason(){ return r; } }
