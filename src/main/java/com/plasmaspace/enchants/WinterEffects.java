package com.plasmaspace.enchants;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;
import java.util.*;

final class WinterEffects implements Listener {
    private final EnchantsPlugin plugin;
    private final Map<UUID,Long> combat = new HashMap<>();
    private final Map<UUID,Location> previous = new HashMap<>();
    private final Map<UUID,Long> frozen = new HashMap<>();
    private final Map<UUID,UUID> guardians = new HashMap<>();
    WinterEffects(EnchantsPlugin plugin) { this.plugin=plugin; }
    private int level(ItemStack item,String id) {
        return plugin.getConfig().getBoolean("winter."+id+".enabled",true)?plugin.level(item,id):0;
    }
    private double number(String id,String key,double fallback) {
        return plugin.getConfig().getDouble("winter."+id+"."+key,fallback);
    }
    private boolean chance(String id,int l,double base) {
        return l>0 && Math.random()<Math.max(0,Math.min(1,number(id,"chance-per-level",base)*l));
    }
    private boolean ready(Player p,String id,int seconds) {
        return plugin.ready(p,"winter-"+id,Math.max(1,(int)number(id,"cooldown-seconds",seconds)));
    }
    private void potion(LivingEntity e,PotionEffectType t,int ticks,int amp) {
        e.addPotionEffect(new PotionEffect(t,ticks,amp,true,false,true));
    }
    private void snow(Location loc,int count) {
        loc.getWorld().spawnParticle(Particle.SNOWFLAKE,loc,count,.45,.5,.45,.02);
    }
    private void freeze(LivingEntity e,int ticks) {
        potion(e,PotionEffectType.SLOWNESS,ticks,6);
        e.setFreezeTicks(Math.max(e.getFreezeTicks(),Math.min(e.getMaxFreezeTicks(),ticks)));
        if(e instanceof Player p) frozen.merge(p.getUniqueId(),System.currentTimeMillis()+ticks*50L,Math::max);
        snow(e.getLocation().add(0,1,0),16);
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR)
    public void damage(EntityDamageEvent e) {
        if(e.getEntity() instanceof Player p) combat.put(p.getUniqueId(),System.currentTimeMillis());
        if(!(e instanceof EntityDamageByEntityEvent hit)) return;
        if(hit.getDamager() instanceof Player p && hit.getEntity() instanceof LivingEntity target && target!=p) {
            combat.put(p.getUniqueId(),System.currentTimeMillis());
            ItemStack hand=p.getInventory().getItemInMainHand();
            int l=level(hand,"ventisca");
            if(chance("ventisca",l,.06)&&ready(p,"ventisca",10)) freeze(target,30+10*l);
            l=level(hand,"beso");
            if(l>0&&ready(p,"beso",3)) {potion(target,PotionEffectType.SLOWNESS,20+20*l,Math.min(2,(l-1)/2));snow(target.getLocation().add(0,1,0),8);}
            l=level(hand,"artica");
            if(l>0&&ready(p,"artica",25)) {
                double r=Math.min(10,1+l); freeze(target,20+10*l);
                for(Entity near:target.getNearbyEntities(r,r,r)) if(near instanceof Monster mob && near!=target && near.getLocation().distanceSquared(target.getLocation())<=r*r) freeze(mob,20+10*l);
                snow(target.getLocation().add(0,1,0),30);
            }
        }
        if(hit.getEntity() instanceof Player p) {
            int l=level(p.getInventory().getChestplate(),"muneco");
            if(chance("muneco",l,.05)&&ready(p,"muneco",60)) {
                Snowman guard=p.getWorld().spawn(p.getLocation(),Snowman.class);
                guard.setCustomName(plugin.tr("Guardián de ", "Guardian of ")+p.getName()); guard.setPersistent(false);
                guardians.put(guard.getUniqueId(),p.getUniqueId());
                if(hit.getDamager() instanceof Monster mob) guard.setTarget(mob);
                plugin.getServer().getScheduler().runTaskLater(plugin,()->{guardians.remove(guard.getUniqueId());guard.remove();},100L+40L*l);
            }
        }
    }
    @EventHandler(ignoreCancelled=true) public void target(EntityTargetLivingEntityEvent e) {
        if(guardians.containsKey(e.getEntity().getUniqueId()) && !(e.getTarget() instanceof Monster)) e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void guardDamage(EntityDamageByEntityEvent e) {
        if(e.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Snowman s && guardians.containsKey(s.getUniqueId()) && !(e.getEntity() instanceof Monster)) e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void fall(EntityDamageEvent e) {
        if(e.getCause()!=EntityDamageEvent.DamageCause.FALL || !(e.getEntity() instanceof Player p)) return;
        int l=level(p.getInventory().getBoots(),"cometa");
        if(l>0) {e.setDamage(e.getDamage()*(1-.2*l));p.getWorld().spawnParticle(Particle.END_ROD,p.getLocation(),8+3*l,.4,.4,.4,.04);}
    }
    @EventHandler(ignoreCancelled=true) public void move(PlayerMoveEvent e) {
        Player p=e.getPlayer(); Location to=e.getTo();
        if(to==null)return;
        if(frozen.getOrDefault(p.getUniqueId(),0L)>System.currentTimeMillis() && (e.getFrom().getX()!=to.getX()||e.getFrom().getZ()!=to.getZ())) {
            Location fixed=to.clone();fixed.setX(e.getFrom().getX());fixed.setZ(e.getFrom().getZ());e.setTo(fixed);
        }
    }
    @EventHandler(ignoreCancelled=true) public void negative(EntityPotionEffectEvent e) {
        if(!(e.getEntity() instanceof Player p)||e.getNewEffect()==null)return;
        PotionEffectType t=e.getNewEffect().getType();
        if(!Set.of(PotionEffectType.POISON,PotionEffectType.WITHER,PotionEffectType.SLOWNESS,PotionEffectType.WEAKNESS,PotionEffectType.HUNGER,PotionEffectType.BLINDNESS,PotionEffectType.DARKNESS,PotionEffectType.MINING_FATIGUE,PotionEffectType.NAUSEA).contains(t))return;
        int l=level(p.getInventory().getHelmet(),"santa");
        if(chance("santa",l,.10)&&ready(p,"santa",5))e.setCancelled(true);
    }
    @EventHandler public void kill(EntityDeathEvent e) {
        Player p=e.getEntity().getKiller();if(p==null)return;
        int l=level(p.getInventory().getItemInMainHand(),"cascabeles");
        if(l>0&&ready(p,"cascabeles",5)){potion(p,PotionEffectType.SPEED,20*(1+2*l),Math.min(2,(l-1)/2));p.playSound(p.getLocation(),Sound.BLOCK_NOTE_BLOCK_BELL,1,1.5f);}
    }
    @EventHandler public void quit(PlayerQuitEvent e){UUID id=e.getPlayer().getUniqueId();combat.remove(id);previous.remove(id);frozen.remove(id);}
    void tick() {
        long now=System.currentTimeMillis();frozen.values().removeIf(t->t<=now);
        for(Player p:Bukkit.getOnlinePlayers()) {
            if(p.isDead())continue;
            var inv=p.getInventory();Location loc=p.getLocation();Location old=previous.put(p.getUniqueId(),loc.clone());
            boolean still=old!=null&&old.getWorld()==loc.getWorld()&&old.distanceSquared(loc)<.01;
            boolean safe=now-combat.getOrDefault(p.getUniqueId(),0L)>10000;
            int l=level(inv.getChestplate(),"corazon");
            if(l>0&&ready(p,"corazon",40))p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(),2*l));
            l=level(inv.getItemInMainHand(),"glacial");
            String biome=loc.getBlock().getBiome().getKey().getKey();
            if(l>0&&(biome.contains("snow")||biome.contains("frozen")||biome.contains("ice")||biome.equals("grove")||biome.equals("jagged_peaks")))potion(p,PotionEffectType.HASTE,40,l-1);
            l=level(inv.getChestplate(),"navidad");
            if(l>0){loc.getWorld().spawnParticle(Particle.HAPPY_VILLAGER,loc.clone().add(0,1,0),2+l,.5,.6,.5,0);if(safe&&ready(p,"navidad",Math.max(5,22-3*l)))potion(p,PotionEffectType.REGENERATION,60,0);}
            l=level(inv.getHelmet(),"chocolate");
            if(l>0&&still&&safe&&ready(p,"chocolate",Math.max(4,20-3*l)))potion(p,PotionEffectType.REGENERATION,60,0);
            l=level(inv.getBoots(),"pisada");if(l>0&&!still&&p.isOnGround())snow(loc,2*l);
            int aura=0;for(ItemStack item:inv.getArmorContents())aura=Math.max(aura,level(item,"aura"));
            if(aura>0)loc.getWorld().spawnParticle(Particle.END_ROD,loc.clone().add(0,1,0),2*aura,.6,.7,.6,.01);
        }
    }
}
