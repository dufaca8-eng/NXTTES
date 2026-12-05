package br.com.nxt.home.storage;

import br.com.nxt.home.claim.Claim;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.*;

public final class ClaimStore {
    private final JavaPlugin plugin;
    private final File file;
    private final Map<UUID, Claim> claims = new LinkedHashMap<>();
    public ClaimStore(JavaPlugin plugin){this.plugin=plugin; this.file=new File(plugin.getDataFolder(),"claims.yml");}
    public void load(){
        claims.clear(); if(!file.exists()) return;
        YamlConfiguration y=YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root=y.getConfigurationSection("claims"); if(root==null)return;
        for(String key:root.getKeys(false)) try {
            ConfigurationSection s=root.getConfigurationSection(key); if(s==null)continue;
            Claim c=new Claim(UUID.fromString(key),UUID.fromString(s.getString("owner")),s.getString("owner-name","Unknown"),s.getString("world"),
                s.getInt("min-x"),s.getInt("min-z"),s.getInt("max-x"),s.getInt("max-z"),s.getBoolean("settings.build"),s.getBoolean("settings.pvp"),s.getBoolean("settings.ender-pearl"),s.getBoolean("settings.fly"));
            for(String m:s.getStringList("members")) try{c.members().add(UUID.fromString(m));}catch(IllegalArgumentException ignored){}
            claims.put(c.id(),c);
        } catch(Exception ex){plugin.getLogger().warning("Claim inválida ignorada em claims.yml: "+key+" ("+ex.getMessage()+")");}
    }
    public synchronized void save(){
        YamlConfiguration y=new YamlConfiguration();
        for(Claim c:claims.values()){
            String p="claims."+c.id()+".";
            y.set(p+"owner",c.owner().toString()); y.set(p+"owner-name",c.ownerName()); y.set(p+"world",c.world());
            y.set(p+"min-x",c.minX()); y.set(p+"max-x",c.maxX()); y.set(p+"min-z",c.minZ()); y.set(p+"max-z",c.maxZ());
            y.set(p+"members",c.members().stream().map(UUID::toString).toList());
            y.set(p+"settings.build",c.build()); y.set(p+"settings.pvp",c.pvp()); y.set(p+"settings.ender-pearl",c.enderPearl()); y.set(p+"settings.fly",c.fly());
        }
        File temp=new File(plugin.getDataFolder(),"claims.yml.tmp");
        try{
            plugin.getDataFolder().mkdirs(); y.save(temp);
            if(file.exists())Files.copy(file.toPath(),new File(plugin.getDataFolder(),"claims.yml.bak").toPath(),StandardCopyOption.REPLACE_EXISTING);
            try{Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException ignored){Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);}
        }catch(IOException e){plugin.getLogger().severe("Falha ao salvar claims: "+e.getMessage());try{Files.deleteIfExists(temp.toPath());}catch(IOException ignored){}}

    }
    public Collection<Claim> all(){return Collections.unmodifiableCollection(claims.values());}
    public Claim at(org.bukkit.Location l){for(Claim c:claims.values())if(c.contains(l))return c;return null;}
    public Claim byId(UUID id){return claims.get(id);}
    public void add(Claim c){claims.put(c.id(),c);save();}
    public void remove(UUID id){claims.remove(id);save();}
    public List<Claim> owned(UUID owner){return claims.values().stream().filter(c->c.owner().equals(owner)).toList();}
    public boolean overlaps(String world,int x1,int z1,int x2,int z2){int ax=Math.min(x1,x2),bx=Math.max(x1,x2),az=Math.min(z1,z2),bz=Math.max(z1,z2);for(Claim c:claims.values())if(c.world().equals(world)&&ax<=c.maxX()&&bx>=c.minX()&&az<=c.maxZ()&&bz>=c.minZ())return true;return false;}
}
