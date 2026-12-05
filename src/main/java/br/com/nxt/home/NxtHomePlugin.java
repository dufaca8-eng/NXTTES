package br.com.nxt.home;

import br.com.nxt.home.claim.Claim;
import br.com.nxt.home.storage.ClaimStore;
import net.milkbowl.vault.economy.Economy;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.Particle;
import org.bukkit.Color;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import java.util.*;

public final class NxtHomePlugin extends JavaPlugin implements Listener, CommandExecutor {
    private ClaimStore store;
    private Economy economy;
    private LuckPerms luckPerms;
    private final Map<UUID, Location> pos1=new HashMap<>(), pos2=new HashMap<>();
    private final Map<UUID, UUID> selected=new HashMap<>();
    private final Map<UUID, Map<Integer, UUID>> listSlots=new HashMap<>();
    private final Map<UUID, Boolean> previousFlight=new HashMap<>();
    private final Map<UUID, UUID> insideFlyClaim=new HashMap<>();
    private final Map<UUID, Long> lastAreaLabel=new HashMap<>();
    private NamespacedKey hologramKey;
    private final Map<UUID, Long> purchasedBlocks=new HashMap<>();
    private File purchasesFile;

    @Override public void onEnable(){
        saveDefaultConfig(); store=new ClaimStore(this); store.load(); hologramKey=new NamespacedKey(this,"claim_hologram"); loadPurchases();
        RegisteredServiceProvider<Economy> eco=getServer().getServicesManager().getRegistration(Economy.class); if(eco!=null)economy=eco.getProvider();
        RegisteredServiceProvider<LuckPerms> lp=getServer().getServicesManager().getRegistration(LuckPerms.class); if(lp!=null)luckPerms=lp.getProvider();
        Objects.requireNonNull(getCommand("homeclaim")).setExecutor(this); Objects.requireNonNull(getCommand("claimadmin")).setExecutor(this); Objects.requireNonNull(getCommand("nxtclaim")).setExecutor(this);
        getServer().getPluginManager().registerEvents(this,this);
        long autosave=Math.max(30,getConfig().getLong("storage.autosave-seconds",60));
        new BukkitRunnable(){@Override public void run(){store.save();}}.runTaskTimerAsynchronously(this,autosave*20,autosave*20);
        getLogger().info("NXT_HOME ativo: "+store.all().size()+" terrenos carregados.");
        refreshHolograms();
        if(getConfig().getBoolean("visuals.border.enabled",true)){
            long period=Math.max(1,getConfig().getLong("visuals.border.interval-ticks",2));
            new BukkitRunnable(){@Override public void run(){for(Player p:Bukkit.getOnlinePlayers())drawBorder(p);}}.runTaskTimer(this,period,period);
        }
    }
    @Override public void onDisable(){for(Player p:Bukkit.getOnlinePlayers()){Boolean old=previousFlight.get(p.getUniqueId());if(old!=null){p.setFlying(false);p.setAllowFlight(old);}}if(store!=null)store.save();savePurchases();}

    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(command.getName().equalsIgnoreCase("homeclaim")){if(!(sender instanceof Player p))return true;openPlayerMenu(p);return true;}
        if(command.getName().equalsIgnoreCase("claimadmin")){if(!(sender instanceof Player p))return true;if(!p.hasPermission("nxthome.admin")){msg(p,"&cSem permissão.");return true;}if(args.length>0&&args[0].equalsIgnoreCase("reload")){reloadConfig();refreshHolograms();msg(p,"&aConfiguração recarregada.");return true;}openAdminMenu(p);return true;}
        if(!(sender instanceof Player p)){sender.sendMessage("Apenas jogadores.");return true;}
        if(args.length==0){msg(p,"&dUse: /nxtclaim pos1, pos2, criar, info, remover, addmember ou delmember.");return true;}
        if(args[0].equalsIgnoreCase("reload")){if(!p.hasPermission("nxthome.admin")){msg(p,"&cSem permissão.");return true;}reloadConfig();refreshHolograms();msg(p,"&aConfiguração recarregada.");return true;}
        switch(args[0].toLowerCase(Locale.ROOT)){
            case "pos1" -> {pos1.put(p.getUniqueId(),p.getLocation().getBlock().getLocation());msg(p,"&aPosição 1 marcada.");}
            case "pos2" -> {pos2.put(p.getUniqueId(),p.getLocation().getBlock().getLocation());msg(p,"&aPosição 2 marcada.");}
            case "criar" -> createClaim(p);
            case "info" -> {Claim c=store.at(p.getLocation());if(c==null)msg(p,"&cVocê não está em um terreno.");else{selected.put(p.getUniqueId(),c.id());openClaimMenu(p,c);}}
            case "remover" -> {Claim c=store.at(p.getLocation());if(c==null||(!c.owner().equals(p.getUniqueId())&&!p.hasPermission("nxthome.admin")))msg(p,"&cVocê não pode remover este terreno.");else{store.remove(c.id());refreshHolograms();msg(p,"&aTerreno removido.");}}
            case "addmember" -> {if(args.length<2){msg(p,"&cUse /nxtclaim addmember <jogador>.");break;}Claim c=store.at(p.getLocation());Player target=Bukkit.getPlayerExact(args[1]);if(c==null||!c.owner().equals(p.getUniqueId())){msg(p,"&cVocê precisa ser dono de um terreno.");break;}if(target==null){msg(p,"&cJogador precisa estar online.");break;}c.members().add(target.getUniqueId());store.save();msg(p,"&aMembro adicionado: "+target.getName());}
            case "delmember" -> {if(args.length<2){msg(p,"&cUse /nxtclaim delmember <jogador>.");break;}Claim c=store.at(p.getLocation());OfflinePlayer target=Bukkit.getOfflinePlayer(args[1]);if(c==null||!c.owner().equals(p.getUniqueId())){msg(p,"&cVocê precisa ser dono de um terreno.");break;}if(!c.members().remove(target.getUniqueId()))msg(p,"&cEste jogador não é membro.");else{store.save();msg(p,"&aMembro removido.");}}
            default -> msg(p,"&cSubcomando desconhecido. Use /nxtclaim.");
        }return true;
    }
    private void createClaim(Player p){
        Location a=pos1.get(p.getUniqueId()),b=pos2.get(p.getUniqueId());if(a==null||b==null){msg(p,"&cMarque /nxtclaim pos1 e /nxtclaim pos2 primeiro.");return;}
        if(!a.getWorld().equals(b.getWorld())){msg(p,"&cAs posições precisam estar no mesmo mundo.");return;}
        if(!allowedWorld(a.getWorld())){msg(p,"&cClaims não estão habilitadas neste mundo.");return;}
        int minX=Math.min(a.getBlockX(),b.getBlockX()),maxX=Math.max(a.getBlockX(),b.getBlockX()),minZ=Math.min(a.getBlockZ(),b.getBlockZ()),maxZ=Math.max(a.getBlockZ(),b.getBlockZ());
        long area=(long)(maxX-minX+1)*(maxZ-minZ+1);long used=store.owned(p.getUniqueId()).stream().mapToLong(Claim::area).sum();
        if(area+used>blockLimit(p)){msg(p,"&cÁrea excede seu limite. Disponível: &f"+(blockLimit(p)-used)+" blocos.");return;}
        if(store.overlaps(a.getWorld().getName(),minX,minZ,maxX,maxZ)){msg(p,"&cEste terreno sobrepõe outro terreno.");return;}
        int maxClaims=getConfig().getInt("claims.max-claims-default",1);if(store.owned(p.getUniqueId()).size()>=maxClaims&&!p.hasPermission("nxthome.admin")){msg(p,"&cVocê atingiu seu limite de terrenos.");return;}
        Claim c=new Claim(UUID.randomUUID(),p.getUniqueId(),p.getName(),a.getWorld().getName(),minX,minZ,maxX,maxZ,getConfig().getBoolean("permissions.defaults.build",false),getConfig().getBoolean("permissions.defaults.pvp",false),getConfig().getBoolean("permissions.defaults.ender-pearl",false),getConfig().getBoolean("permissions.defaults.fly",false));store.add(c);refreshHolograms();msg(p,"&aTerreno criado! Área: &f"+area+" blocos.");
    }
    private void loadPurchases(){purchasesFile=new File(getDataFolder(),"purchases.yml");if(!purchasesFile.exists())return;YamlConfiguration y=YamlConfiguration.loadConfiguration(purchasesFile);for(String key:y.getKeys(false))try{purchasedBlocks.put(UUID.fromString(key),y.getLong(key));}catch(IllegalArgumentException ignored){}}
    private void savePurchases(){YamlConfiguration y=new YamlConfiguration();purchasedBlocks.forEach((id,amount)->y.set(id.toString(),amount));try{getDataFolder().mkdirs();y.save(purchasesFile);}catch(IOException ex){getLogger().severe("Falha ao salvar compras: "+ex.getMessage());}}
    private void purchaseBlocks(Player p){if(economy==null){msg(p,"&cEconomia indisponível: instale Vault e um provedor econômico.");return;}double price=getConfig().getDouble("claims.purchase-price",0);int amount=getConfig().getInt("claims.blocks-per-purchase",300);if(price<=0||amount<=0){msg(p,"&cCompra ainda não configurada pelo administrador.");return;}var result=economy.withdrawPlayer(p,price);if(!result.transactionSuccess()){msg(p,"&cSaldo insuficiente ou transação recusada.");return;}purchasedBlocks.merge(p.getUniqueId(),(long)amount,Long::sum);savePurchases();msg(p,"&aCompra concluída: +"+amount+" blocos. Novo limite: "+blockLimit(p)+".");}
    private long blockLimit(Player p){
        long best=getConfig().getLong("claims.default-blocks",900);String group="default";
        if(luckPerms!=null){User u=luckPerms.getUserManager().getUser(p.getUniqueId());if(u!=null&&!u.getPrimaryGroup().isBlank())group=u.getPrimaryGroup();}
        best=getConfig().getLong("limits.groups."+group+".blocks",best);
        if(getConfig().getConfigurationSection("limits.groups")!=null)for(String g:getConfig().getConfigurationSection("limits.groups").getKeys(false))if(p.hasPermission("nxthome.limit."+g))best=Math.max(best,getConfig().getLong("limits.groups."+g+".blocks",best));
        return best+purchasedBlocks.getOrDefault(p.getUniqueId(),0L);
    }
    private boolean allowedWorld(World w){List<String> worlds=getConfig().getStringList("settings.claim-worlds");return worlds.isEmpty()||worlds.contains(w.getName());}
    private void openClaimsList(Player p){Inventory inv=menu("&5NXT_HOME &8- Meus terrenos",54);Map<Integer,UUID> slots=new HashMap<>();int[] available={10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34,37,38,39,40,41,42,43,};int i=0;for(Claim c:store.owned(p.getUniqueId())){if(i>=available.length)break;int slot=available[i++];put(inv,slot,Material.GRASS_BLOCK,"&dTerreno "+c.width()+"x"+c.length(),"&7Mundo: "+c.world(),"&7Área: "+c.area()+" blocos");slots.put(slot,c.id());}listSlots.put(p.getUniqueId(),slots);p.openInventory(inv);}
    private void openAdminClaimsList(Player p){Inventory inv=menu("&4NXT_HOME &8- Todos os terrenos",54);Map<Integer,UUID> slots=new HashMap<>();int[] available={10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34,37,38,39,40,41,42,43};int i=0;for(Claim c:store.all()){if(i>=available.length)break;int slot=available[i++];put(inv,slot,Material.GRASS_BLOCK,"&c"+c.ownerName(),"&7Mundo: "+c.world(),"&7Área: "+c.width()+"x"+c.length());slots.put(slot,c.id());}listSlots.put(p.getUniqueId(),slots);p.openInventory(inv);}
    private void openPlayerMenu(Player p){Inventory inv=menu("&5&lNXT_HOME &8- Terrenos",27);put(inv,10,Material.MAP,"&dMeus terrenos","&7Ver e selecionar seus terrenos");put(inv,12,Material.SHIELD,"&dTerreno atual","&7Configurar onde você está");put(inv,14,Material.NAME_TAG,"&dCriar terreno","&7Marque pos1/pos2 e use /nxtclaim criar");put(inv,16,Material.BOOK,"&dAjuda","&7/nxtclaim pos1 | pos2 | criar | info | remover");put(inv,18,Material.GOLD_INGOT,"&6Comprar blocos","&7Pacote: "+getConfig().getInt("claims.blocks-per-purchase",300),"&7Preço: "+getConfig().getDouble("claims.purchase-price",0));p.openInventory(inv);}
    private void openClaimMenu(Player p,Claim c){Inventory inv=menu("&5&lTerreno &8- Configurações",27);put(inv,10,Material.BRICKS,"&dConstrução: "+state(c.build()),"&7Clique para alternar");put(inv,11,Material.IRON_SWORD,"&dPvP: "+state(c.pvp()),"&7Clique para alternar");put(inv,12,Material.ENDER_PEARL,"&dEnder Pearl: "+state(c.enderPearl()),"&7Clique para alternar");put(inv,13,Material.FEATHER,"&dFly: "+state(c.fly()),"&7Clique para alternar");put(inv,15,Material.PLAYER_HEAD,"&dMembros","&7/nxtclaim addmember <jogador>","&7/nxtclaim delmember <jogador>","&7Membros: "+c.members().size());put(inv,22,Material.ARROW,"&cVoltar","&7Menu principal");p.openInventory(inv);}
    private void openAdminMenu(Player p){Inventory inv=menu("&4&lNXT_HOME &8- Administração",27);put(inv,10,Material.PLAYER_HEAD,"&cConsultar terrenos","&7Total registrado: "+store.all().size());put(inv,12,Material.COMPARATOR,"&cLimites por cargo","&7Abrir editor de limites");put(inv,14,Material.GOLD_INGOT,"&cEconomia","&7Pacote: "+getConfig().getInt("claims.blocks-per-purchase",300)+" blocos","&7Preço: "+getConfig().getDouble("claims.purchase-price",0));put(inv,16,Material.MAP,"&cMigração ClaimPlus","&7Verificar dados e backup");put(inv,22,Material.BARRIER,"&cFechar","&7Fechar painel");p.openInventory(inv);}
    private void openLimitsMenu(Player p){Inventory inv=menu("&4NXT_HOME &8- Limites",27);put(inv,11,Material.STONE,"&edefault: "+getConfig().getInt("limits.groups.default.blocks",900),"&7Clique +300 | Shift-clique -300 blocos");put(inv,15,Material.DIAMOND,"&bVIP: "+getConfig().getInt("limits.groups.vip.blocks",3000),"&7Clique +300 | Shift-clique -300 blocos");put(inv,22,Material.ARROW,"&cVoltar","&7Painel administrativo");p.openInventory(inv);}
    private Inventory menu(String title,int size){return Bukkit.createInventory(null,size,ChatColor.translateAlternateColorCodes('&',title));}
    private void put(Inventory i,int slot,Material m,String name,String... lore){ItemStack it=new ItemStack(m);ItemMeta meta=it.getItemMeta();meta.setDisplayName(ChatColor.translateAlternateColorCodes('&',name));meta.setLore(Arrays.stream(lore).map(s->ChatColor.translateAlternateColorCodes('&',s)).toList());it.setItemMeta(meta);i.setItem(slot,it);}
    private String state(boolean b){return b?"&aATIVADO":"&cDESATIVADO";} private void msg(Player p,String s){p.sendMessage(ChatColor.translateAlternateColorCodes('&',getConfig().getString("settings.prefix","&8[&5NXT_HOME&8] &7")+s));}

    @EventHandler public void onMenuClick(InventoryClickEvent e){if(!(e.getWhoClicked() instanceof Player p))return;String title=e.getView().getTitle();if(!title.contains("NXT_HOME")&&!title.contains("Configurações"))return;e.setCancelled(true);if(e.getClickedInventory()!=e.getView().getTopInventory()||e.getCurrentItem()==null)return;int s=e.getRawSlot();
        if(title.contains("Meus terrenos")||title.contains("Todos os terrenos")){UUID id=listSlots.getOrDefault(p.getUniqueId(),Map.of()).get(s);if(id!=null){selected.put(p.getUniqueId(),id);Claim c=store.byId(id);if(c!=null)openClaimMenu(p,c);}return;}
        if(title.contains("Limites")){if(s==22){openAdminMenu(p);return;}String group=s==11?"default":s==15?"vip":null;if(group!=null){int current=getConfig().getInt("limits.groups."+group+".blocks",group.equals("vip")?3000:900);int next=Math.max(0,current+(e.isShiftClick()?-300:300));getConfig().set("limits.groups."+group+".blocks",next);saveConfig();openLimitsMenu(p);}return;}
        if(title.contains("Administração")){if(s==22)p.closeInventory();else if(s==10){openAdminClaimsList(p);}else if(s==12){openLimitsMenu(p);}else if(s==14){p.closeInventory();msg(p,economy==null?"&cVault/economia não disponível.":"&aVault conectado. Compras permanecem desativadas enquanto purchase-price estiver zerado.");}else if(s==16){p.closeInventory();msg(p,"&eMigração segura: nenhum registro ClaimPlus veio neste ZIP. Envie a pasta data original para validar e importar sem perda.");}return;}
        if(title.contains("Configurações")){Claim c=store.byId(selected.get(p.getUniqueId()));if(c==null||(!c.owner().equals(p.getUniqueId())&&!p.hasPermission("nxthome.admin"))){p.closeInventory();return;}switch(s){case 10->c.build(!c.build());case 11->c.pvp(!c.pvp());case 12->c.enderPearl(!c.enderPearl());case 13->{c.fly(!c.fly());if(!c.fly()&&insideFlyClaim.remove(p.getUniqueId())!=null){Boolean old=previousFlight.remove(p.getUniqueId());if(old!=null){p.setFlying(false);p.setAllowFlight(old);}}}case 15->{p.closeInventory();msg(p,"&eMembros: /nxtclaim addmember <jogador> ou /nxtclaim delmember <jogador>.");return;}case 22->{openPlayerMenu(p);return;}default->{return;}}store.save();openClaimMenu(p,c);return;}
        if(s==12){Claim c=store.at(p.getLocation());if(c==null)msg(p,"&cVocê não está em um terreno.");else{selected.put(p.getUniqueId(),c.id());openClaimMenu(p,c);}}else if(s==10){if(store.owned(p.getUniqueId()).isEmpty())msg(p,"&eVocê ainda não possui terrenos.");else openClaimsList(p);}else if(s==14){p.closeInventory();msg(p,"&eUse /nxtclaim pos1, /nxtclaim pos2 e /nxtclaim criar.");}else if(s==16){p.closeInventory();msg(p,"&dAjuda: /homeclaim abre este menu. /nxtclaim pos1 e pos2 marcam a área; /nxtclaim criar confirma.");}else if(s==18){p.closeInventory();purchaseBlocks(p);}}
    @EventHandler public void onDrag(InventoryDragEvent e){String t=e.getView().getTitle();if(t.contains("NXT_HOME")||t.contains("Configurações"))e.setCancelled(true);}
    @EventHandler public void onBreak(BlockBreakEvent e){protect(e.getPlayer(),e.getBlock().getLocation(),e);}
    @EventHandler public void onPlace(BlockPlaceEvent e){protect(e.getPlayer(),e.getBlock().getLocation(),e);}
    @EventHandler public void onInteract(PlayerInteractEvent e){if(e.getClickedBlock()==null)return;Claim c=store.at(e.getClickedBlock().getLocation());if(c!=null&&!c.trusted(e.getPlayer().getUniqueId())&&!c.build()&&!e.getPlayer().hasPermission("nxthome.admin")){e.setCancelled(true);msg(e.getPlayer(),"&cVocê não tem permissão neste terreno.");}}
    private void protect(Player p,Location l,Cancellable e){Claim c=store.at(l);if(c!=null&&!c.trusted(p.getUniqueId())&&!c.build()&&!p.hasPermission("nxthome.admin")){e.setCancelled(true);msg(p,"&cEste terreno está protegido.");}}
    @EventHandler public void onPvp(EntityDamageByEntityEvent e){if(!(e.getEntity() instanceof Player victim)||!(e.getDamager() instanceof Player attacker))return;Claim c=store.at(victim.getLocation());if(c!=null&&!c.pvp()){e.setCancelled(true);msg(attacker,"&cPvP desativado neste terreno.");}}
    @EventHandler public void onPearl(PlayerTeleportEvent e){if(e.getCause()!=PlayerTeleportEvent.TeleportCause.ENDER_PEARL||e.getTo()==null)return;Claim c=store.at(e.getTo());if(c!=null&&!c.enderPearl()&&!c.trusted(e.getPlayer().getUniqueId())){e.setCancelled(true);msg(e.getPlayer(),"&cEnder Pearls desativadas neste terreno.");}}
    @EventHandler public void onMove(PlayerMoveEvent e){if(e.getTo()==null||e.getFrom().getBlockX()==e.getTo().getBlockX()&&e.getFrom().getBlockZ()==e.getTo().getBlockZ())return;Player p=e.getPlayer();Claim c=store.at(e.getTo());boolean shouldFly=c!=null&&c.fly()&&c.trusted(p.getUniqueId());UUID current=insideFlyClaim.get(p.getUniqueId());if(shouldFly&&(current==null||!current.equals(c.id()))){previousFlight.putIfAbsent(p.getUniqueId(),p.getAllowFlight());insideFlyClaim.put(p.getUniqueId(),c.id());p.setAllowFlight(true);}else if(!shouldFly&&current!=null){insideFlyClaim.remove(p.getUniqueId());Boolean old=previousFlight.remove(p.getUniqueId());if(old!=null){p.setFlying(false);p.setAllowFlight(old);}}}
    private void refreshHolograms(){
        for(World w:Bukkit.getWorlds())for(org.bukkit.entity.Entity entity:w.getEntities())if(entity instanceof TextDisplay td&&td.getPersistentDataContainer().has(hologramKey,PersistentDataType.BYTE))td.remove();
        if(!getConfig().getBoolean("visuals.hologram.enabled",true))return;
        for(Claim c:store.all()){
            World w=Bukkit.getWorld(c.world());if(w==null)continue;
            int x=(c.minX()+c.maxX())/2,z=(c.minZ()+c.maxZ())/2;int y=w.getHighestBlockYAt(x,z)+2;
            List<String> lines=getConfig().getStringList("visuals.hologram.lines");StringBuilder text=new StringBuilder();
            for(String line:lines){if(text.length()>0)text.append('\n');text.append(line.replace("%owner%",c.ownerName()).replace("%width%",String.valueOf(c.width())).replace("%length%",String.valueOf(c.length())));}
            final String rendered=ChatColor.translateAlternateColorCodes('&',text.toString());
            w.spawn(new Location(w,x+0.5,y,z+0.5),TextDisplay.class,td->{td.setText(rendered);td.setBillboard(Display.Billboard.CENTER);td.setShadowed(true);td.setSeeThrough(false);td.setPersistent(true);td.getPersistentDataContainer().set(hologramKey,PersistentDataType.BYTE,(byte)1);});
        }
    }
    private void drawBorder(Player p){
        Claim c=store.at(p.getLocation());if(c==null)return;
        int y=p.getLocation().getBlockY();double step=Math.max(2.0,Math.max(c.width(),c.length())/8.0);
        Particle.DustOptions dust=new Particle.DustOptions(Color.fromRGB(150,40,220),1.2f);
        for(double x=c.minX();x<=c.maxX()+1;x+=step){p.spawnParticle(Particle.DUST,new Location(p.getWorld(),x+0.5,y+0.2,c.minZ()+0.5),1,0,0,0,0,dust);p.spawnParticle(Particle.DUST,new Location(p.getWorld(),x+0.5,y+0.2,c.maxZ()+0.5),1,0,0,0,0,dust);}
        for(double z=c.minZ();z<=c.maxZ()+1;z+=step){p.spawnParticle(Particle.DUST,new Location(p.getWorld(),c.minX()+0.5,y+0.2,z+0.5),1,0,0,0,0,dust);p.spawnParticle(Particle.DUST,new Location(p.getWorld(),c.maxX()+0.5,y+0.2,z+0.5),1,0,0,0,0,dust);}
        if(getConfig().getBoolean("visuals.area-label.enabled",true)&&getConfig().getBoolean("visuals.area-label.show-square-dimensions",true)){long now=System.currentTimeMillis();long last=lastAreaLabel.getOrDefault(p.getUniqueId(),0L);if(now-last>=1500){p.sendActionBar(ChatColor.LIGHT_PURPLE+"NXT_HOME  "+c.width()+" x "+c.length()+" blocos");lastAreaLabel.put(p.getUniqueId(),now);}}
    }
    @EventHandler public void onExplode(BlockExplodeEvent e){e.blockList().removeIf(block->store.at(block.getLocation())!=null);}
    @EventHandler public void onEntityExplode(EntityExplodeEvent e){e.blockList().removeIf(block->store.at(block.getLocation())!=null);}
    @EventHandler public void onPistonExtend(BlockPistonExtendEvent e){if(store.at(e.getBlock().getLocation())!=null||e.getBlocks().stream().anyMatch(b->store.at(b.getRelative(e.getDirection()).getLocation())!=null))e.setCancelled(true);}
    @EventHandler public void onPistonRetract(BlockPistonRetractEvent e){if(store.at(e.getBlock().getLocation())!=null||e.getBlocks().stream().anyMatch(b->store.at(b.getRelative(e.getDirection()).getLocation())!=null))e.setCancelled(true);}
    @EventHandler public void onEntityChangeBlock(org.bukkit.event.entity.EntityChangeBlockEvent e){if(store.at(e.getBlock().getLocation())!=null)e.setCancelled(true);}
    @EventHandler public void onBlockSpread(BlockSpreadEvent e){if(store.at(e.getBlock().getLocation())!=null)e.setCancelled(true);}
    @EventHandler public void onBlockBurn(BlockBurnEvent e){if(store.at(e.getBlock().getLocation())!=null)e.setCancelled(true);}
    @EventHandler public void onBlockIgnite(BlockIgniteEvent e){if(e.getBlock()!=null&&store.at(e.getBlock().getLocation())!=null)e.setCancelled(true);}
    @EventHandler public void onEntityInteract(PlayerInteractEntityEvent e){Claim c=store.at(e.getRightClicked().getLocation());if(c!=null&&!c.trusted(e.getPlayer().getUniqueId())&&!c.build()&&!e.getPlayer().hasPermission("nxthome.admin"))e.setCancelled(true);}
    @EventHandler public void onBucket(PlayerBucketEmptyEvent e){protect(e.getPlayer(),e.getBlock().getRelative(e.getBlockFace()).getLocation(),e);}
    @EventHandler public void onBucketFill(PlayerBucketFillEvent e){protect(e.getPlayer(),e.getBlock().getLocation(),e);}
    @EventHandler public void onQuit(PlayerQuitEvent e){pos1.remove(e.getPlayer().getUniqueId());pos2.remove(e.getPlayer().getUniqueId());selected.remove(e.getPlayer().getUniqueId());listSlots.remove(e.getPlayer().getUniqueId());lastAreaLabel.remove(e.getPlayer().getUniqueId());insideFlyClaim.remove(e.getPlayer().getUniqueId());previousFlight.remove(e.getPlayer().getUniqueId());}
}
