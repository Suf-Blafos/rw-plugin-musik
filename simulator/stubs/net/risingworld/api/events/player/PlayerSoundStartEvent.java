package net.risingworld.api.events.player; import net.risingworld.api.objects.Player; import net.risingworld.api.sounds.Sound;
public class PlayerSoundStartEvent extends PlayerEvent { Sound s; float d, sp; public PlayerSoundStartEvent(Player p, Sound s, float d, float sp){ this.p=p; this.s=s; this.d=d; this.sp=sp; }
 public Sound getSound(){ return s; } public int getSoundID(){ return s.getID(); } public boolean isGameSound(){ return false; } public float getDuration(){ return d; } public float getStartPosition(){ return sp; } }
