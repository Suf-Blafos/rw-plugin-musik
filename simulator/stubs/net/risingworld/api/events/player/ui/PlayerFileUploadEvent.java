package net.risingworld.api.events.player.ui; import net.risingworld.api.objects.*;
public class PlayerFileUploadEvent extends net.risingworld.api.events.player.PlayerEvent { public enum Result { Success, UploadsDisabled, TooLarge, AlreadyExists, Cancelled, Disconnected, FileChanged, ChecksumMismatch, Timeout, Error }
 Result r; java.io.File t; public PlayerFileUploadEvent(Player p, Result r, java.io.File t){ this.p=p; this.r=r; this.t=t; }
 public Result getResult(){ return r; } public boolean isSuccessful(){ return r==Result.Success; } public java.io.File getTargetFile(){ return t; } }