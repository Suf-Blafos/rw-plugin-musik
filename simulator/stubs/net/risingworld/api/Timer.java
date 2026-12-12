package net.risingworld.api;
public class Timer { public float interval; public Runnable task; public boolean killed;
  public Timer(float i, float d, int r, Runnable t){ interval=i; task=t; } public void start(){ Sim.timers.add(this);} public void kill(){ killed=true; Sim.timers.remove(this);} }