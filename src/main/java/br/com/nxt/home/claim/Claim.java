package br.com.nxt.home.claim;

import org.bukkit.Location;
import org.bukkit.World;
import java.util.*;

public final class Claim {
    private final UUID id;
    private final UUID owner;
    private final String ownerName;
    private final String world;
    private final int minX, maxX, minZ, maxZ;
    private final Set<UUID> members = new HashSet<>();
    private boolean build, pvp, enderPearl, fly;

    public Claim(UUID id, UUID owner, String ownerName, String world, int x1, int z1, int x2, int z2,
                 boolean build, boolean pvp, boolean enderPearl, boolean fly) {
        this.id=id; this.owner=owner; this.ownerName=ownerName; this.world=world;
        this.minX=Math.min(x1,x2); this.maxX=Math.max(x1,x2); this.minZ=Math.min(z1,z2); this.maxZ=Math.max(z1,z2);
        this.build=build; this.pvp=pvp; this.enderPearl=enderPearl; this.fly=fly;
    }
    public UUID id(){return id;} public UUID owner(){return owner;} public String ownerName(){return ownerName;}
    public String world(){return world;} public int minX(){return minX;} public int maxX(){return maxX;}
    public int minZ(){return minZ;} public int maxZ(){return maxZ;}
    public int width(){return maxX-minX+1;} public int length(){return maxZ-minZ+1;}
    public long area(){return (long)width()*length();}
    public boolean build(){return build;} public void build(boolean v){build=v;}
    public boolean pvp(){return pvp;} public void pvp(boolean v){pvp=v;}
    public boolean enderPearl(){return enderPearl;} public void enderPearl(boolean v){enderPearl=v;}
    public boolean fly(){return fly;} public void fly(boolean v){fly=v;}
    public Set<UUID> members(){return members;}
    public boolean contains(Location l){return l!=null && l.getWorld()!=null && world.equals(l.getWorld().getName()) && l.getBlockX()>=minX && l.getBlockX()<=maxX && l.getBlockZ()>=minZ && l.getBlockZ()<=maxZ;}
    public boolean trusted(UUID id){return owner.equals(id)||members.contains(id);}
}
