package net.risingworld.api;
import java.util.*; import net.risingworld.api.objects.Player;
public class Server { public static List<Player> players = new ArrayList<>();
  public static Player[] getAllPlayers(){ return players.toArray(new Player[0]); }
  public static Player getPlayer(int id){ for (Player p : players) if (p.getID()==id) return p; return null; }   // Sitzungs-ID, NICHT die DB-ID
  public static Player getPlayerByDbID(int id){ for (Player p : players) if (p.getDbID()==id) return p; return null; }
  public static Player getPlayerByUID(String u){ for (Player p : players) if (p.getUID().equals(u)) return p; return null; } }