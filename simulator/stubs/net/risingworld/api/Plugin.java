package net.risingworld.api;
public abstract class Plugin { public static String PATH = "/tmp/musiksim";
  public abstract void onEnable(); public abstract void onDisable();
  public String getPath(){ return PATH; } public String getName(){ return "Musik"; }
  public final void registerEventListener(net.risingworld.api.events.Listener l){ Sim.listener = l; } }