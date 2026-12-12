package net.risingworld.api;
import java.util.*;
public class Sim { public static Object listener; public static List<Timer> timers = new ArrayList<>(); public static List<String> log = new ArrayList<>();
  public static int nextId = 1; public static int assets = 0, disposed = 0, refresh = 0; }