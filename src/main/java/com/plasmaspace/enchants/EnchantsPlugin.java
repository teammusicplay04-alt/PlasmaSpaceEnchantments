package com.plasmaspace.enchants;

import org.bukkit.enchantments.Enchantment;
import org.bukkit.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.view.AnvilView;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.util.Vector;
import java.util.*;

public final class EnchantsPlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private static final Map<String,String> NAMES = new LinkedHashMap<>();
    static {
        NAMES.put("mineria","Minería"); NAMES.put("enganche","Enganche Instantáneo");
        NAMES.put("guardia","Guardia Explosivo"); NAMES.put("invisibilidad","Invisibilidad");
        NAMES.put("estallido","Estallido"); NAMES.put("destructor","Destructor de Mundos");
        NAMES.put("shadow","Capa Shadow"); NAMES.put("alma","Ligado al Alma");
        NAMES.put("batman","Batman"); NAMES.put("velocidad","Velocidad");
        NAMES.put("thor","Thor"); NAMES.put("decapitacion","Decapitación");
        NAMES.put("caida","Caída Divina"); NAMES.put("hemorragia","Hemorragia");
        NAMES.put("reflector","Reflector"); NAMES.put("replantador","Replantador");
    }
    static {
        NAMES.put("ventisca","Ventisca");
        NAMES.put("muneco","Muñeco de Nieve");
        NAMES.put("santa","Bendición de Santa");
        NAMES.put("corazon","Corazón Invernal");
        NAMES.put("artica","Tormenta Ártica");
        NAMES.put("glacial","Pico Glacial");
        NAMES.put("navidad","Aura Navideña");
        NAMES.put("cometa","Cometa de Navidad");
        NAMES.put("pisada","Pisada Nevada");
        NAMES.put("permanencia","Permanencia Abyssal"); NAMES.put("toxicidad","Toxicidad");
        NAMES.put("suerte_minera","Suerte Minera"); NAMES.put("reparadora","Reparadora");
        NAMES.put("smelter","Smelter"); NAMES.put("telekinesis","Telekinesis");
        NAMES.put("cascabeles","Cascabeles");
        NAMES.put("chocolate","Chocolate Caliente");
        NAMES.put("beso","Beso del Invierno");
        NAMES.put("aura","Efectos de Aura");
    }

    private static final Map<String,String> EN_NAMES = Map.ofEntries(
        Map.entry("mineria","Mining"),
        Map.entry("enganche","Instant Hook"),
        Map.entry("guardia","Explosive Guard"),
        Map.entry("invisibilidad","Invisibility"),
        Map.entry("estallido","Burst"),
        Map.entry("destructor","Worldbreaker"),
        Map.entry("shadow","Shadow Cloak"),
        Map.entry("alma","Soulbound"),
        Map.entry("batman","Batman"),
        Map.entry("velocidad","Speed"),
        Map.entry("thor","Thor"),
        Map.entry("decapitacion","Decapitation"),
        Map.entry("caida","Divine Fall"),
        Map.entry("hemorragia","Bleeding"),
        Map.entry("reflector","Reflector"),
        Map.entry("replantador","Replanter"),
        Map.entry("ventisca","Blizzard"),
        Map.entry("muneco","Snowman"),
        Map.entry("santa","Santa’s Blessing"),
        Map.entry("corazon","Winter Heart"),
        Map.entry("artica","Arctic Storm"),
        Map.entry("glacial","Glacial Pickaxe"),
        Map.entry("navidad","Christmas Aura"),
        Map.entry("cometa","Christmas Comet"),
        Map.entry("pisada","Snowy Steps"),
        Map.entry("cascabeles","Jingle Bells"),
        Map.entry("chocolate","Hot Chocolate"),
        Map.entry("beso","Winter Kiss"),
        Map.entry("aura","Aura Effects"),
        Map.entry("permanencia","Abyssal Permanence"), Map.entry("toxicidad","Toxicity"),
        Map.entry("suerte_minera","Mining Fortune"), Map.entry("reparadora","Mender"),
        Map.entry("smelter","Smelter"), Map.entry("telekinesis","Telekinesis"));
    private boolean english() { return "en".equalsIgnoreCase(getConfig().getString("language", "es")); }
    String tr(String es, String en) { return english() ? en : es; }
    private String enchantName(String id) { return english() ? EN_NAMES.get(id) : NAMES.get(id); }
    private NamespacedKey key;
    private NamespacedKey extractorKey;
    private record ExtractionChoice(String customId, Enchantment vanilla, int level) {}
    private static final class ExtractorMenu implements InventoryHolder {
        private final UUID playerId;
        private final ItemStack target;
        private final Map<Integer, ExtractionChoice> choices = new LinkedHashMap<>();
        private Inventory inventory;
        private ExtractorMenu(Player player, ItemStack target) { this.playerId=player.getUniqueId(); this.target=target.clone(); }
        @Override public Inventory getInventory() { return inventory; }
    }
    private final Map<String,Long> cooldowns = new HashMap<>();
    private final Set<UUID> guards = new HashSet<>();
    private final Map<UUID,List<ItemStack>> soulItems = new HashMap<>();
    private final Random random = new Random();
    @Override public void onEnable() {
        saveDefaultConfig(); key = new NamespacedKey(this,"enchants"); extractorKey = new NamespacedKey(this,"extractor");
        getServer().getPluginManager().registerEvents(this,this);
        WinterEffects winter = new WinterEffects(this);
        getServer().getPluginManager().registerEvents(winter,this);
        getServer().getScheduler().runTaskTimer(this,winter::tick,20L,20L);
        PluginCommand cmd = Objects.requireNonNull(getCommand("psenchant"));
        cmd.setExecutor(this);
        cmd.setTabCompleter(this);
        getServer().getScheduler().runTaskTimer(this,this::tickEquipment,20L,40L);
    }
    private Map<String,Integer> readLevels(ItemStack item) {
        Map<String,Integer> levels=new LinkedHashMap<>();
        if(item==null || !item.hasItemMeta()) return levels;
        String raw=item.getItemMeta().getPersistentDataContainer().get(key,PersistentDataType.STRING);
        if(raw==null || raw.isBlank()) return levels;
        for(String part:raw.split(",")) {
            String[] fields=part.split(":",2);
            String id=fields[0].trim(); if(!NAMES.containsKey(id)) continue;
            int level=1;
            if(fields.length==2) try {level=Integer.parseInt(fields[1]);} catch(NumberFormatException ignored) {}
            levels.put(id,Math.max(1,Math.min(5,level)));
        }
        return levels;
    }
    int level(ItemStack item,String id) {return readLevels(item).getOrDefault(id,0);}
    private boolean has(ItemStack item,String id) {return level(item,id)>0;}
    private int equippedLevel(Player p,String id) {
        int max=level(p.getInventory().getItemInMainHand(),id);
        for(ItemStack item:p.getInventory().getArmorContents()) max=Math.max(max,level(item,id));
        return max;
    }
    private boolean equipped(Player p,String id) {return equippedLevel(p,id)>0;}
    private String roman(int n) {return new String[]{"","I","II","III","IV","V"}[Math.max(1,Math.min(5,n))];}
    private ItemStack apply(ItemStack item,String id,int newLevel) {
        ItemStack result=item.clone(); ItemMeta meta=result.getItemMeta();
        Map<String,Integer> levels=readLevels(result);
        levels.put(id,Math.max(1,Math.min(5,newLevel)));
        meta.getPersistentDataContainer().set(key,PersistentDataType.STRING,
            String.join(",",levels.entrySet().stream().map(e->e.getKey()+":"+e.getValue()).toList()));
        List<String> lore=meta.hasLore()?new ArrayList<>(Objects.requireNonNull(meta.getLore())):new ArrayList<>();
        for(String name:java.util.stream.Stream.concat(NAMES.values().stream(), EN_NAMES.values().stream()).toList()) lore.removeIf(line->ChatColor.stripColor(line).matches(java.util.regex.Pattern.quote(name)+"( (I|II|III|IV|V))?"));
        for(var entry:levels.entrySet()) lore.add(ChatColor.LIGHT_PURPLE+enchantName(entry.getKey())+" "+roman(entry.getValue()));
        if (result.getType() == Material.ENCHANTED_BOOK) {
            // Rebuild generated book lore from PDC, including combined books.
            lore.clear();
            List<String> titles = new ArrayList<>();
            for (var entry : levels.entrySet()) {
                String enchant = entry.getKey();
                String title = enchantName(enchant) + " " + roman(entry.getValue());
                titles.add(title);
                lore.add("");
                if (levels.size() > 1) {
                    lore.add(ChatColor.LIGHT_PURPLE + title);
                    lore.add("");
                }
                for (String line : description(enchant)) lore.add(ChatColor.GRAY + line);
                lore.add("");
                lore.add(ChatColor.GREEN + tr("Aplicable en:", "Applicable to:"));
                lore.add(ChatColor.GRAY + compatibleLabel(enchant));
                lore.add("");
                lore.add(ChatColor.YELLOW + tr("Nivel máximo: V", "Maximum level: V"));
            }
            meta.setDisplayName(ChatColor.LIGHT_PURPLE + (titles.size() == 1
                ? tr("Libro: ", "Book: ") + titles.get(0) : tr("Libro de encantamientos", "Enchantment Book")));
        }
        meta.setLore(lore);result.setItemMeta(meta);return result;
    }
    private List<String> description(String id) {
        if (english()) return switch (id) {
            case "mineria" -> List.of("Grants Haste while holding", "the enchanted tool.");
            case "enganche" -> List.of("Automatically reels in the rod when", "a fish bites and grants experience.");
            case "guardia" -> List.of("Summons creeper guards when", "your health is low.");
            case "invisibilidad" -> List.of("Chance to become invisible", "when hitting an enemy.");
            case "estallido" -> List.of("Grants Strength and Fire Resistance.");
            case "destructor" -> List.of("Damages monsters near the target", "with the Ender Dragon roar.");
            case "shadow" -> List.of("At low health, grants invisibility and", "attempts to move you behind the attacker.");
            case "alma" -> List.of("Chance to keep the item on death,", "guaranteed at level V.");
            case "batman" -> List.of("Grants Night Vision while wearing a helmet.");
            case "velocidad" -> List.of("Grants Speed while wearing boots.");
            case "thor" -> List.of("Chance to summon visual lightning", "when hitting an enemy.");
            case "decapitacion" -> List.of("Chance to obtain a player head", "when eliminating that player.");
            case "caida" -> List.of("Prevents damage from high falls.");
            case "hemorragia" -> List.of("Chance to inflict Poison and Hunger", "when hitting an enemy.");
            case "reflector" -> List.of("Chance to block projectiles.");
            case "replantador" -> List.of("Replants mature crops if you have", "seeds, may save seeds.");
            case "ventisca" -> List.of("Chance to temporarily freeze", "an enemy when hitting it.");
            case "muneco" -> List.of("Chance to summon a temporary snow golem", "when attacked.");
            case "santa" -> List.of("Chance to block certain", "negative effects.");
            case "corazon" -> List.of("Periodically grants absorption hearts.");
            case "artica" -> List.of("Freezes the target and nearby monsters.");
            case "glacial" -> List.of("Grants Haste in cold biomes.");
            case "navidad" -> List.of("Creates particles and grants regeneration", "outside combat.");
            case "cometa" -> List.of("Reduces fall damage.");
            case "pisada" -> List.of("Leaves snow particles while walking.");
            case "cascabeles" -> List.of("Grants Speed when eliminating enemies.");
            case "chocolate" -> List.of("Grants regeneration while standing still", "and outside combat.");
            case "beso" -> List.of("Slows enemies and creates snow particles.");
            case "aura" -> List.of("Creates glowing particles around", "the player.");
            case "permanencia" -> List.of("Reduces item durability loss; level V", "prevents durability damage completely.");
            case "toxicidad" -> List.of("Chance to poison enemies and", "increase their hunger when hit.");
            case "suerte_minera" -> List.of("Grants bonus experience when", "mining blocks that drop experience.");
            case "reparadora" -> List.of("Chance to prevent armor durability", "loss when it takes damage.");
            case "smelter" -> List.of("Automatically smelts compatible", "ore and material drops.");
            case "telekinesis" -> List.of("Sends mined block drops directly", "into your inventory.");
            default -> List.of();
        };
        return switch (id) {
            case "mineria" -> List.of("Otorga Prisa Minera mientras sostienes", "la herramienta encantada.");
            case "enganche" -> List.of("Recoge la caña automáticamente al picar", "un pez y otorga experiencia.");
            case "guardia" -> List.of("Invoca creepers guardianes cuando", "tu salud es baja.");
            case "invisibilidad" -> List.of("Probabilidad de volverte invisible", "al golpear a un enemigo.");
            case "estallido" -> List.of("Otorga Fuerza y Resistencia al Fuego.");
            case "destructor" -> List.of("Daña monstruos cercanos al objetivo", "con el rugido del Ender Dragon.");
            case "shadow" -> List.of("Con poca vida, te vuelve invisible e", "intenta llevarte detrás del atacante.");
            case "alma" -> List.of("Probabilidad de conservar el objeto", "al morir; garantizado en nivel V.");
            case "batman" -> List.of("Otorga visión nocturna al equipar el casco.");
            case "velocidad" -> List.of("Otorga Velocidad al equipar las botas.");
            case "thor" -> List.of("Probabilidad de invocar un rayo visual", "al golpear a un enemigo.");
            case "decapitacion" -> List.of("Probabilidad de obtener la cabeza", "de un jugador al eliminarlo.");
            case "caida" -> List.of("Evita el daño por caídas altas.");
            case "hemorragia" -> List.of("Probabilidad de aplicar Veneno y Hambre", "al golpear a un enemigo.");
            case "reflector" -> List.of("Probabilidad de bloquear proyectiles.");
            case "replantador" -> List.of("Replanta cultivos maduros si tienes", "semillas; puede ahorrar semillas.");
            case "ventisca" -> List.of("Probabilidad de congelar temporalmente", "al enemigo al golpearlo.");
            case "muneco" -> List.of("Probabilidad de invocar un gólem de nieve", "temporal al recibir un ataque.");
            case "santa" -> List.of("Probabilidad de bloquear ciertos", "efectos negativos.");
            case "corazon" -> List.of("Otorga corazones de absorción", "periódicamente.");
            case "artica" -> List.of("Congela al objetivo y a monstruos", "cercanos.");
            case "glacial" -> List.of("Otorga Prisa Minera en biomas fríos.");
            case "navidad" -> List.of("Genera partículas y otorga regeneración", "fuera de combate.");
            case "cometa" -> List.of("Reduce el daño por caída.");
            case "pisada" -> List.of("Deja partículas de nieve al caminar.");
            case "cascabeles" -> List.of("Otorga Velocidad al eliminar enemigos.");
            case "chocolate" -> List.of("Otorga regeneración al permanecer", "quieto y fuera de combate.");
            case "beso" -> List.of("Ralentiza al enemigo y genera", "partículas de nieve.");
            case "aura" -> List.of("Genera partículas luminosas alrededor", "del jugador.");
            case "permanencia" -> List.of("Reduce el desgaste del objeto; en nivel V", "evita por completo el daño de durabilidad.");
            case "toxicidad" -> List.of("Probabilidad de envenenar enemigos y", "aumentar su hambre al golpearlos.");
            case "suerte_minera" -> List.of("Otorga experiencia adicional al minar", "bloques que normalmente dan experiencia.");
            case "reparadora" -> List.of("Probabilidad de evitar el desgaste", "de la armadura al recibir daño.");
            case "smelter" -> List.of("Funde automáticamente minerales", "y materiales compatibles.");
            case "telekinesis" -> List.of("Envía los drops de bloques minados", "directamente a tu inventario.");
            default -> List.of();
        };
    }
    private String compatibleLabel(String id) {
        return switch (id) {
            case "mineria", "replantador" -> tr("Picos, hachas, azadas y palas", "Pickaxes, axes, hoes and shovels");
            case "enganche" -> tr("Cañas de pescar", "Fishing rods");
            case "batman", "santa", "chocolate" -> tr("Cascos (incluido el de tortuga)", "Helmets (including turtle shells)");
            case "velocidad", "caida", "cometa", "pisada" -> tr("Botas", "Boots");
            case "guardia", "shadow", "reflector", "estallido", "aura" -> tr("Armaduras y élitros", "Armor and elytra");
            case "invisibilidad", "destructor", "thor", "decapitacion", "hemorragia" -> tr("Espadas, hachas, mazas y tridentes", "Swords, axes, maces and tridents");
            case "ventisca", "artica", "cascabeles", "beso" -> tr("Espadas", "Swords");
            case "muneco", "corazon", "navidad" -> tr("Pecheras", "Chestplates");
            case "glacial" -> tr("Picos", "Pickaxes");
            case "alma" -> tr("Cualquier objeto", "Any item");
            case "permanencia" -> tr("Objetos con durabilidad", "Durable items");
            case "toxicidad" -> tr("Espadas, hachas, mazas y tridentes", "Swords, axes, maces and tridents");
            case "suerte_minera", "smelter", "telekinesis" -> tr("Picos", "Pickaxes");
            case "reparadora" -> tr("Armaduras y élitros", "Armor and elytra");
            default -> tr("No disponible", "Unavailable");
        };
    }
    private ItemStack book(String id,int level) {
        ItemStack item=new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta=item.getItemMeta();meta.setDisplayName(ChatColor.LIGHT_PURPLE+tr("Libro: ", "Book: ")+enchantName(id)+" "+roman(level));
        item.setItemMeta(meta);return apply(item,id,level);
    }
    private boolean isExtractor(ItemStack item) {
        return item != null && item.hasItemMeta()
            && item.getItemMeta().getPersistentDataContainer().has(extractorKey, PersistentDataType.BYTE);
    }
    private ItemStack createExtractor() {
        ItemStack item = new ItemStack(Material.BLAZE_POWDER);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + ChatColor.BOLD.toString() + tr("Extractor de encantamientos", "Enchantment Extractor"));
        meta.setLore(List.of("", ChatColor.GRAY + tr("Clic derecho para seleccionar", "Right-click to select"),
            ChatColor.GRAY + tr("un encantamiento del objeto", "an enchantment from the item"),
            ChatColor.GRAY + tr("que sostienes en la otra mano.", "held in your offhand."), "",
            ChatColor.YELLOW + tr("Un solo uso", "Single use")));
        meta.getPersistentDataContainer().set(extractorKey, PersistentDataType.BYTE, (byte)1);
        item.setItemMeta(meta);
        return item;
    }
    private void openExtractorMenu(Player player) {
        ItemStack target = player.getInventory().getItemInOffHand();
        if (target == null || target.getType().isAir()) {
            player.sendMessage(ChatColor.RED + tr("Sostén el objeto que quieres modificar en tu mano secundaria.", "Hold the item you want to modify in your offhand."));
            return;
        }
        Map<String,Integer> custom = readLevels(target);
        Map<Enchantment,Integer> vanilla = new LinkedHashMap<>();
        if (target.getItemMeta() instanceof EnchantmentStorageMeta stored) vanilla.putAll(stored.getStoredEnchants());
        else if (target.hasItemMeta()) vanilla.putAll(target.getItemMeta().getEnchants());
        if (custom.isEmpty() && vanilla.isEmpty()) {
            player.sendMessage(ChatColor.RED + tr("El objeto de tu mano secundaria no tiene encantamientos.", "Your offhand item has no enchantments."));
            return;
        }
        ExtractorMenu holder = new ExtractorMenu(player, target);
        holder.inventory = Bukkit.createInventory(holder, 54, tr("Extractor de encantamientos", "Enchantment Extractor"));
        int slot = 0;
        for (var entry : custom.entrySet()) {
            ItemStack option = new ItemStack(Material.ENCHANTED_BOOK);
            ItemMeta meta = option.getItemMeta();
            meta.setDisplayName(ChatColor.LIGHT_PURPLE + enchantName(entry.getKey()));
            meta.setLore(List.of(ChatColor.GRAY + tr("Nivel: ", "Level: ") + roman(entry.getValue()), "", ChatColor.YELLOW + tr("Clic para extraer", "Click to extract")));
            option.setItemMeta(meta);
            holder.inventory.setItem(slot, option);
            holder.choices.put(slot, new ExtractionChoice(entry.getKey(), null, entry.getValue()));
            slot++;
        }
        for (var entry : vanilla.entrySet()) {
            if (slot >= holder.inventory.getSize()) break;
            String name = entry.getKey().getKey().getKey().replace('_', ' ');
            name = Arrays.stream(name.split(" ")).map(w -> w.isEmpty() ? w : w.substring(0,1).toUpperCase(Locale.ROOT)+w.substring(1)).collect(java.util.stream.Collectors.joining(" "));
            ItemStack option = new ItemStack(Material.ENCHANTED_BOOK);
            ItemMeta meta = option.getItemMeta();
            meta.setDisplayName(ChatColor.AQUA + name);
            meta.setLore(List.of(ChatColor.GRAY + tr("Nivel: ", "Level: ") + roman(Math.min(5, entry.getValue())), "", ChatColor.YELLOW + tr("Clic para extraer", "Click to extract")));
            option.setItemMeta(meta);
            holder.inventory.setItem(slot, option);
            holder.choices.put(slot, new ExtractionChoice(null, entry.getKey(), entry.getValue()));
            slot++;
        }
        player.openInventory(holder.inventory);
    }
    @EventHandler(ignoreCancelled=true)
    public void onExtractorUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        if (!isExtractor(player.getInventory().getItemInMainHand())) return;
        if (event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR && event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        event.setCancelled(true);
        openExtractorMenu(player);
    }
    @EventHandler public void onExtractorMenuClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof ExtractorMenu holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !holder.playerId.equals(player.getUniqueId())) return;
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) return;
        ExtractionChoice choice = holder.choices.get(event.getRawSlot());
        if (choice != null) extractEnchantment(player, holder, choice);
    }
    @EventHandler public void onExtractorMenuDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof ExtractorMenu) event.setCancelled(true);
    }
    private void extractEnchantment(Player player, ExtractorMenu holder, ExtractionChoice choice) {
        ItemStack extractor = player.getInventory().getItemInMainHand();
        ItemStack target = player.getInventory().getItemInOffHand();
        if (!isExtractor(extractor) || target == null || !target.isSimilar(holder.target)) {
            player.closeInventory();
            player.sendMessage(ChatColor.RED + tr("La herramienta o el objeto cambió. Inténtalo de nuevo.", "The tool or target item changed. Try again."));
            return;
        }
        ItemStack updated = target.clone();
        ItemStack book;
        if (choice.customId() != null) {
            Map<String,Integer> levels = readLevels(updated);
            Integer extracted = levels.remove(choice.customId());
            if (extracted == null) return;
            ItemMeta meta = updated.getItemMeta();
            if (levels.isEmpty()) meta.getPersistentDataContainer().remove(key);
            else meta.getPersistentDataContainer().set(key, PersistentDataType.STRING,
                String.join(",", levels.entrySet().stream().map(e -> e.getKey()+":"+e.getValue()).toList()));
            updated.setItemMeta(meta);
            if (updated.getType() == Material.ENCHANTED_BOOK) {
                if (levels.isEmpty()) {
                    ItemMeta clean = updated.getItemMeta(); clean.setLore(null); clean.setDisplayName(null); updated.setItemMeta(clean);
                } else {
                    var first = levels.entrySet().iterator().next();
                    updated = apply(updated, first.getKey(), first.getValue());
                }
            } else {
                ItemMeta clean = updated.getItemMeta();
                List<String> lore = clean.hasLore() ? new ArrayList<>(Objects.requireNonNull(clean.getLore())) : new ArrayList<>();
                String removedName = enchantName(choice.customId());
                lore.removeIf(line -> ChatColor.stripColor(line).matches(java.util.regex.Pattern.quote(removedName)+" (I|II|III|IV|V)"));
                clean.setLore(lore.isEmpty() ? null : lore); updated.setItemMeta(clean);
            }
            book = book(choice.customId(), extracted);
        } else {
            ItemMeta meta = updated.getItemMeta();
            if (meta instanceof EnchantmentStorageMeta stored) {
                if (!stored.hasStoredEnchant(choice.vanilla())) return;
                stored.removeStoredEnchant(choice.vanilla());
                updated.setItemMeta(stored);
            } else {
                if (!meta.hasEnchant(choice.vanilla())) return;
                meta.removeEnchant(choice.vanilla()); updated.setItemMeta(meta);
            }
            book = new ItemStack(Material.ENCHANTED_BOOK);
            EnchantmentStorageMeta bookMeta = (EnchantmentStorageMeta)book.getItemMeta();
            bookMeta.addStoredEnchant(choice.vanilla(), choice.level(), true);
            book.setItemMeta(bookMeta);
        }
        player.getInventory().setItemInOffHand(updated);
        if (extractor.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
        else { extractor.setAmount(extractor.getAmount()-1); player.getInventory().setItemInMainHand(extractor); }
        Map<Integer,ItemStack> overflow = player.getInventory().addItem(book);
        for (ItemStack item : overflow.values()) player.getWorld().dropItemNaturally(player.getLocation(), item);
        player.closeInventory();
        player.sendMessage(ChatColor.GREEN + tr("Encantamiento extraído correctamente.", "Enchantment extracted successfully."));
        player.playSound(player.getLocation(), Sound.BLOCK_BLAZE_POWDER_BREAK, 1.0f, 1.2f);
    }

    @EventHandler(ignoreCancelled=true)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        ItemStack base=event.getInventory().getItem(0), ingredient=event.getInventory().getItem(1);
        if(base==null || base.getType().isAir() || ingredient==null) return;
        Map<String,Integer> additions=readLevels(ingredient);
        if(additions.isEmpty()) return;
        if(base.getAmount()!=1 || (ingredient.getType()!=Material.ENCHANTED_BOOK &&
            base.getType()!=ingredient.getType())) {event.setResult(null);return;}
        ItemStack result=base.clone();int changes=0;
        for(var entry:additions.entrySet()) {
            String id=entry.getKey();
            if(!compatible(base.getType(),id) && base.getType()!=Material.ENCHANTED_BOOK) {event.setResult(null);return;}
            int old=level(result,id), incoming=entry.getValue();
            int updated=old==incoming?Math.min(5,old+1):Math.max(old,incoming);
            if(updated>old) {result=apply(result,id,updated);changes+=updated-old;}
        }
        if(changes==0) {event.setResult(null);return;}
        int cost=Math.max(1,getConfig().getInt("anvil.levels-per-enchantment",5))*changes;
        event.getView().setRepairCost(cost);
        event.setResult(result);
    }
    private boolean compatible(Material material, String id) {
        String type = material.name();
        boolean helmet = type.endsWith("_HELMET") || material == Material.TURTLE_HELMET;
        boolean boots = type.endsWith("_BOOTS");
        boolean armor = helmet || boots || type.endsWith("_CHESTPLATE") || type.endsWith("_LEGGINGS")
                || material == Material.ELYTRA;
        boolean weapon = type.endsWith("_SWORD") || type.endsWith("_AXE") || material == Material.MACE
                || material == Material.TRIDENT;
        return switch (id) {
            case "mineria", "replantador" -> type.endsWith("_PICKAXE") || type.endsWith("_AXE")
                    || type.endsWith("_HOE") || type.endsWith("_SHOVEL");
            case "enganche" -> material == Material.FISHING_ROD;
            case "batman" -> helmet;
            case "velocidad", "caida" -> boots;
            case "guardia", "shadow", "reflector", "estallido" -> armor;
            case "invisibilidad", "destructor", "thor", "decapitacion", "hemorragia" -> weapon;
            case "ventisca", "artica", "cascabeles", "beso" -> type.endsWith("_SWORD");
            case "muneco", "corazon", "navidad" -> type.endsWith("_CHESTPLATE");
            case "santa", "chocolate" -> helmet;
            case "cometa", "pisada" -> boots;
            case "glacial" -> type.endsWith("_PICKAXE");
            case "aura" -> armor;
            case "alma" -> material != Material.AIR;
            case "permanencia" -> material.getMaxDurability() > 0;
            case "toxicidad" -> weapon;
            case "suerte_minera", "smelter", "telekinesis" -> type.endsWith("_PICKAXE");
            case "reparadora" -> armor;
            default -> false;
        };
    }
    private boolean chance(String path,int level) {
        return level>0 && random.nextDouble()<Math.min(1.0,
            getConfig().getDouble("settings."+path)*level);
    }
    boolean ready(Player p,String id,int seconds) {
        String k=p.getUniqueId()+":"+id; long now=System.currentTimeMillis();
        if(cooldowns.getOrDefault(k,0L)>now) return false;
        cooldowns.put(k,now+seconds*1000L); return true;
    }
    private int seconds(String name) {return getConfig().getInt("settings."+name+"-cooldown-seconds",30);}
    private int scaledCooldown(String name,int level) {return Math.max(1,(int)Math.ceil(seconds(name)*(1.0-0.12*(level-1))));}
    private void effect(Player p,PotionEffectType type,int duration,int amplifier) {
        p.addPotionEffect(new PotionEffect(type,duration,amplifier,true,false,true));
    }
    private void tickEquipment() {
        for(Player p:Bukkit.getOnlinePlayers()) {
            if(has(p.getInventory().getItemInMainHand(),"mineria")) effect(p,PotionEffectType.HASTE,80,Math.min(4,level(p.getInventory().getItemInMainHand(),"mineria")-1));
            if(has(p.getInventory().getHelmet(),"batman")) effect(p,PotionEffectType.NIGHT_VISION,200+level(p.getInventory().getHelmet(),"batman")*100,0);
            if(has(p.getInventory().getBoots(),"velocidad")) effect(p,PotionEffectType.SPEED,80,Math.min(4,level(p.getInventory().getBoots(),"velocidad")-1));
            if(equipped(p,"estallido")) {effect(p,PotionEffectType.STRENGTH,80,Math.min(4,equippedLevel(p,"estallido")-1)); effect(p,PotionEffectType.FIRE_RESISTANCE,80,0);}
        }
    }
    @EventHandler(ignoreCancelled=true) public void onHit(EntityDamageByEntityEvent e) {
        Player attacker=e.getDamager() instanceof Player p?p:null;
        if(attacker!=null && e.getEntity() instanceof LivingEntity target) {
            if(has(attacker.getInventory().getItemInMainHand(),"invisibilidad") && chance("invisibility-chance",level(attacker.getInventory().getItemInMainHand(),"invisibilidad")) && ready(attacker,"invisibilidad",seconds("invisibility")))
                effect(attacker,PotionEffectType.INVISIBILITY,(getConfig().getInt("settings.invisibility-seconds",5)+level(attacker.getInventory().getItemInMainHand(),"invisibilidad")*2)*20,0);
            if(has(attacker.getInventory().getItemInMainHand(),"toxicidad") && chance("toxicity-chance",level(attacker.getInventory().getItemInMainHand(),"toxicidad"))) {
                int lvl=level(attacker.getInventory().getItemInMainHand(),"toxicidad");
                target.addPotionEffect(new PotionEffect(PotionEffectType.POISON,60+20*lvl,Math.min(1,(lvl-1)/3)));
                target.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER,80+20*lvl,Math.min(2,(lvl-1)/2)));
            }
            if(has(attacker.getInventory().getItemInMainHand(),"hemorragia") && chance("bleeding-chance",level(attacker.getInventory().getItemInMainHand(),"hemorragia"))) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.POISON,40+20*level(attacker.getInventory().getItemInMainHand(),"hemorragia"),0));
                target.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER,60+20*level(attacker.getInventory().getItemInMainHand(),"hemorragia"),0));
            }
            if(has(attacker.getInventory().getItemInMainHand(),"thor") && chance("thor-chance",level(attacker.getInventory().getItemInMainHand(),"thor")) && ready(attacker,"thor",scaledCooldown("thor",level(attacker.getInventory().getItemInMainHand(),"thor"))))
                target.getWorld().strikeLightningEffect(target.getLocation());
            if(has(attacker.getInventory().getItemInMainHand(),"destructor") && ready(attacker,"destructor",scaledCooldown("worldbreaker",level(attacker.getInventory().getItemInMainHand(),"destructor")))) {
                double radius=getConfig().getDouble("settings.worldbreaker-radius",12)*(0.5+0.5*level(attacker.getInventory().getItemInMainHand(),"destructor"));
                double damage=getConfig().getDouble("settings.worldbreaker-damage",6)*level(attacker.getInventory().getItemInMainHand(),"destructor")/3.0;
                for(Entity nearby:target.getNearbyEntities(radius,radius,radius))
                    if(nearby instanceof Monster mob && mob!=target) mob.damage(damage,attacker);
                target.getWorld().spawnParticle(Particle.EXPLOSION,target.getLocation(),3);
                // Reproduce el sonido individualmente para cada jugador dentro del alcance.
                // Esto evita que el volumen alto dependa solo de la atenuación de Minecraft.
                double soundRadius = Math.max(0, getConfig().getDouble("settings.worldbreaker-sound-radius", 64.0));
                float soundVolume = (float) Math.max(0, getConfig().getDouble("settings.worldbreaker-sound-volume", 4.0));
                float soundPitch = (float) Math.max(0.5, Math.min(2.0, getConfig().getDouble("settings.worldbreaker-sound-pitch", 0.75)));
                Location impact = target.getLocation();
                for (Player listener : impact.getWorld().getPlayers()) {
                    if (listener.getLocation().distanceSquared(impact) <= soundRadius * soundRadius) {
                        listener.playSound(listener.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, soundVolume, soundPitch);
                    }
                }
            }
        }
        if(e.getEntity() instanceof Player victim) {
            if(e.getDamager() instanceof Projectile && equipped(victim,"reflector") && chance("reflector-chance",equippedLevel(victim,"reflector"))) {e.setCancelled(true); return;}
            double remaining=victim.getHealth()-e.getFinalDamage();
            if(remaining>0 && remaining<=getConfig().getDouble("settings.shadow-health",6)+equippedLevel(victim,"shadow")-1 && equipped(victim,"shadow") && e.getDamager() instanceof LivingEntity source && ready(victim,"shadow",scaledCooldown("shadow",equippedLevel(victim,"shadow")))) {
                Vector back=source.getLocation().getDirection().normalize().multiply(-1.5);
                Location destination=source.getLocation().clone().add(back); destination.setDirection(source.getLocation().toVector().subtract(destination.toVector()));
                if(destination.getBlock().isPassable() && destination.clone().add(0,1,0).getBlock().isPassable()) victim.teleport(destination);
                effect(victim,PotionEffectType.INVISIBILITY,60+40*equippedLevel(victim,"shadow"),0);
            }
            if(remaining>0 && remaining<=getConfig().getDouble("settings.explosive-guard-health",6)+equippedLevel(victim,"guardia")-1 && equipped(victim,"guardia") && ready(victim,"guardia",scaledCooldown("explosive-guard",equippedLevel(victim,"guardia")))) {
                for(int i=0;i<Math.min(5,equippedLevel(victim,"guardia"));i++) {
                    Creeper c=victim.getWorld().spawn(victim.getLocation().add(Math.cos(i*2*Math.PI/Math.max(1,equippedLevel(victim,"guardia")))*2,0,Math.sin(i*2*Math.PI/Math.max(1,equippedLevel(victim,"guardia")))*2),Creeper.class);
                    c.setCustomName(ChatColor.GREEN+tr("Guardia de ", "Guard of ")+victim.getName()); c.setCustomNameVisible(true);
                    guards.add(c.getUniqueId());
                    if(e.getDamager() instanceof LivingEntity source) c.setTarget(source);
                    getServer().getScheduler().runTaskLater(this,()->{guards.remove(c.getUniqueId());if(c.isValid())c.remove();},200L);
                }
            }
        }
    }
    @EventHandler public void onGuardExplosion(EntityExplodeEvent e) {
        if(guards.contains(e.getEntity().getUniqueId())) {e.blockList().clear();guards.remove(e.getEntity().getUniqueId());}
    }
    @EventHandler(ignoreCancelled=true) public void onItemDurability(PlayerItemDamageEvent e) {
        ItemStack item=e.getItem();
        int permanence=level(item,"permanencia");
        if(permanence>0 && random.nextDouble()<permanence/5.0) { e.setCancelled(true); return; }
        int mender=level(item,"reparadora");
        if(mender>0 && isArmor(item.getType()) && random.nextDouble()<mender/5.0) e.setCancelled(true);
    }
    private boolean isArmor(Material material) {
        String name=material.name();
        return name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE") || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS") || material==Material.TURTLE_HELMET || material==Material.ELYTRA;
    }
    @EventHandler(ignoreCancelled=true) public void onFall(EntityDamageEvent e) {
        if(e.getEntity() instanceof Player p && e.getCause()==EntityDamageEvent.DamageCause.FALL && has(p.getInventory().getBoots(),"caida") && p.getFallDistance()>=Math.max(3,getConfig().getDouble("settings.divine-fall-min-blocks",8)-level(p.getInventory().getBoots(),"caida"))) e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void onFish(PlayerFishEvent e) {
        if(e.getState()==PlayerFishEvent.State.BITE && has(e.getPlayer().getInventory().getItemInMainHand(),"enganche")) {
            Player p=e.getPlayer();
            getServer().getScheduler().runTask(this,()->{if(p.isOnline() && e.getHook().isValid()) {
                e.getHook().remove(); p.getWorld().dropItemNaturally(p.getLocation(),new ItemStack(Material.COD));
                p.giveExp(level(p.getInventory().getItemInMainHand(),"enganche")+random.nextInt(3));
            }});
        }
    }
    @EventHandler(ignoreCancelled=true) public void onDeath(PlayerDeathEvent e) {
        Player p=e.getEntity(); List<ItemStack> keep=new ArrayList<>();
        if(e.getKeepInventory()) return;
        Iterator<ItemStack> it=e.getDrops().iterator();
        while(it.hasNext()) {ItemStack item=it.next();if(has(item,"alma") && random.nextDouble()<level(item,"alma")/5.0){keep.add(item.clone());it.remove();}}
        if(!keep.isEmpty()) soulItems.put(p.getUniqueId(),keep);
        Player killer=p.getKiller();
        if(killer!=null && has(killer.getInventory().getItemInMainHand(),"decapitacion") && chance("decapitation-chance",level(killer.getInventory().getItemInMainHand(),"decapitacion"))) {
            ItemStack head=new ItemStack(Material.PLAYER_HEAD); SkullMeta meta=(SkullMeta)head.getItemMeta();
            meta.setOwningPlayer(p);head.setItemMeta(meta);e.getDrops().add(head);
        }
    }
    @EventHandler public void onRespawn(PlayerRespawnEvent e) {
        List<ItemStack> items=soulItems.remove(e.getPlayer().getUniqueId());if(items==null)return;
        getServer().getScheduler().runTaskLater(this,()->{for(ItemStack item:items) {
            Map<Integer,ItemStack> extra=e.getPlayer().getInventory().addItem(item);
            for(ItemStack remaining:extra.values())e.getPlayer().getWorld().dropItemNaturally(e.getPlayer().getLocation(),remaining);
        }},2L);
    }
    @EventHandler(ignoreCancelled=true) public void onMiningFortune(BlockBreakEvent e) {
        ItemStack tool=e.getPlayer().getInventory().getItemInMainHand();
        int lvl=level(tool,"suerte_minera");
        if(lvl<=0 || e.getExpToDrop()<=0) return;
        double bonusChance=0.10+0.075*(lvl-1);
        if(random.nextDouble()<bonusChance) e.setExpToDrop(e.getExpToDrop()+Math.max(1,(int)Math.ceil(e.getExpToDrop()*bonusChance)));
    }
    @EventHandler(ignoreCancelled=true) public void onBlockDrops(BlockDropItemEvent e) {
        Player player=e.getPlayer();
        ItemStack tool=player.getInventory().getItemInMainHand();
        int smeltLevel=level(tool,"smelter"), teleLevel=level(tool,"telekinesis");
        if(smeltLevel<=0 && teleLevel<=0) return;
        for(org.bukkit.entity.Item dropped : new ArrayList<>(e.getItems())) {
            ItemStack stack=dropped.getItemStack();
            if(smeltLevel>0) {
                Material smelted=smeltResult(stack.getType());
                if(smelted!=null) { stack.setType(smelted); dropped.setItemStack(stack); }
            }
            if(teleLevel>0) {
                Map<Integer,ItemStack> leftovers=player.getInventory().addItem(stack.clone());
                dropped.remove();
                for(ItemStack leftover:leftovers.values()) player.getWorld().dropItemNaturally(player.getLocation(),leftover);
            }
        }
    }
    private Material smeltResult(Material input) {
        return switch(input) {
            case RAW_IRON -> Material.IRON_INGOT; case RAW_GOLD -> Material.GOLD_INGOT;
            case RAW_COPPER -> Material.COPPER_INGOT; case ANCIENT_DEBRIS -> Material.NETHERITE_SCRAP;
            case IRON_ORE, DEEPSLATE_IRON_ORE -> Material.IRON_INGOT;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE, NETHER_GOLD_ORE -> Material.GOLD_INGOT;
            case COPPER_ORE, DEEPSLATE_COPPER_ORE -> Material.COPPER_INGOT;
            case SAND, RED_SAND -> Material.GLASS; case COBBLESTONE -> Material.STONE;
            case STONE -> Material.SMOOTH_STONE; case CLAY_BALL -> Material.BRICK;
            default -> null;
        };
    }
    @EventHandler(ignoreCancelled=true) public void onHarvest(BlockBreakEvent e) {
        Block block=e.getBlock();if(!has(e.getPlayer().getInventory().getItemInMainHand(),"replantador"))return;
        if(!(block.getBlockData() instanceof Ageable age) || age.getAge()!=age.getMaximumAge())return;
        Material seed=switch(block.getType()) {case WHEAT->Material.WHEAT_SEEDS;case CARROTS->Material.CARROT;case POTATOES->Material.POTATO;case BEETROOTS->Material.BEETROOT_SEEDS;default->null;};
        if(seed==null)return;
        ItemStack needed=new ItemStack(seed);
        if(!e.getPlayer().getInventory().containsAtLeast(needed,1))return;
        getServer().getScheduler().runTask(this,()->{
            if(block.getType()!=Material.AIR)return;
            if(random.nextDouble()>=level(e.getPlayer().getInventory().getItemInMainHand(),"replantador")/5.0) for(ItemStack stack:e.getPlayer().getInventory().getStorageContents()) if(stack!=null && stack.getType()==seed && stack.getAmount()>0) {stack.setAmount(stack.getAmount()-1);break;}
            block.setType(switch(seed) {case WHEAT_SEEDS->Material.WHEAT;case CARROT->Material.CARROTS;case POTATO->Material.POTATOES;default->Material.BEETROOTS;});
        });
    }
    private boolean canInfo(CommandSender sender) {
        return sender.hasPermission("plasmaspaceenchants.info") || sender.hasPermission("plasmaspaceenchants.admin");
    }
    private void showInfo(CommandSender sender) {
        sender.sendMessage(ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        sender.sendMessage(ChatColor.AQUA + "PlasmaSpace Custom Enchantments");
        sender.sendMessage(ChatColor.GRAY + tr("Versión: ", "Version: ") + ChatColor.GREEN + getPluginMeta().getVersion());
        sender.sendMessage(ChatColor.GRAY + tr("Desarrollador: ", "Developer: ") + ChatColor.WHITE + "PlasmaSpace Entertainment");
        sender.sendMessage(ChatColor.GRAY + tr("Encantamientos: ", "Enchantments: ") + ChatColor.GREEN + NAMES.size());
        sender.sendMessage(ChatColor.GRAY + tr("Nivel máximo: ", "Maximum level: ") + ChatColor.YELLOW + "V");
        sender.sendMessage(ChatColor.GOLD + tr("Comandos disponibles:", "Available commands:"));
        sender.sendMessage(ChatColor.AQUA + "/psenchant info" + ChatColor.GRAY + tr(" - Información del plugin.", " - Plugin information."));
        if (sender.hasPermission("plasmaspaceenchants.admin")) {
            sender.sendMessage(ChatColor.AQUA + "/psenchant list" + ChatColor.GRAY + tr(" - Lista de IDs.", " - List enchantment IDs."));
            sender.sendMessage(ChatColor.AQUA + "/psenchant extractor [jugador]" + ChatColor.GRAY + tr(" - Entrega un extractor de un solo uso.", " - Gives a single-use extractor."));
            sender.sendMessage(ChatColor.AQUA + tr("/psenchant give <id> [nivel] [jugador]", "/psenchant give <id> [level] [player]") + ChatColor.GRAY + tr(" - Entrega un libro.", " - Gives a book."));
            sender.sendMessage(ChatColor.AQUA + tr("/psenchant apply <id> [nivel] [jugador]", "/psenchant apply <id> [level] [player]") + ChatColor.GRAY + tr(" - Encanta el objeto en mano.", " - Enchants the held item."));
            sender.sendMessage(ChatColor.AQUA + "/psenchant refresh" + ChatColor.GRAY + tr(" - Actualiza el lore del objeto en mano (solo jugadores).", " - Refreshes held item lore (players only)."));
            sender.sendMessage(ChatColor.AQUA + "/psenchant reload" + ChatColor.GRAY + tr(" - Recarga la configuración.", " - Reloads configuration."));
            sender.sendMessage(ChatColor.GRAY + tr("Desde consola, indica el jugador en give y apply.", "From console, specify the player for give and apply."));
        }
        sender.sendMessage(Component.text("Web: ", NamedTextColor.YELLOW).append(Component.text("entert.plasmaspacestudios.com", NamedTextColor.AQUA).clickEvent(ClickEvent.openUrl("https://entert.plasmaspacestudios.com/"))));
        sender.sendMessage(ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
    }
    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        boolean admin = sender.hasPermission("plasmaspaceenchants.admin");
        if (args.length == 1) {
            if (canInfo(sender)) options.add("info");
            if (admin) options.addAll(List.of("list", "give", "apply", "extractor", "refresh", "reload"));
        } else if (admin && args.length == 2 && args[0].equalsIgnoreCase("extractor")) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (!(sender instanceof Player viewer) || viewer.canSee(player)) options.add(player.getName());
            }
        } else if (admin && args.length >= 2 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("apply"))) {
            if (args.length == 2) options.addAll(NAMES.keySet());
            if (args.length == 3) options.addAll(List.of("1", "2", "3", "4", "5"));
            if (args.length == 3 || args.length == 4) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (!(sender instanceof Player viewer) || viewer.canSee(player)) options.add(player.getName());
                }
            }
        }
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args) {
        if(args.length==0 || args[0].equalsIgnoreCase("info")) {
            if(canInfo(sender)) showInfo(sender); else sender.sendMessage(tr("Sin permiso.", "No permission."));
            return true;
        }
        if(!sender.hasPermission("plasmaspaceenchants.admin")){sender.sendMessage(tr("Sin permiso.", "No permission."));return true;}
        if(args[0].equalsIgnoreCase("list")){sender.sendMessage(ChatColor.GOLD+tr("Encantamientos: ", "Enchantments: ")+String.join(", ",NAMES.keySet()));return true;}
        if(args[0].equalsIgnoreCase("extractor")) {
            Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player p ? p : null);
            if (target == null) { sender.sendMessage(tr("Uso: /psenchant extractor [jugador]", "Usage: /psenchant extractor [player]")); return true; }
            Map<Integer,ItemStack> overflow = target.getInventory().addItem(createExtractor());
            for (ItemStack item : overflow.values()) target.getWorld().dropItemNaturally(target.getLocation(), item);
            sender.sendMessage(ChatColor.GREEN + tr("Extractor entregado a ", "Extractor given to ") + target.getName());
            return true;
        }
        if(args[0].equalsIgnoreCase("refresh")) {
            if (!(sender instanceof Player player)) {sender.sendMessage(tr("Solo jugadores.", "Players only."));return true;}
            ItemStack held=player.getInventory().getItemInMainHand();
            Map<String,Integer> existing=readLevels(held);
            if(existing.isEmpty()) {sender.sendMessage(tr("Sostén un objeto con encantamientos personalizados.", "Hold an item with custom enchantments."));return true;}
            var first=existing.entrySet().iterator().next();
            player.getInventory().setItemInMainHand(apply(held,first.getKey(),first.getValue()));
            sender.sendMessage(tr("Lore actualizado.", "Lore refreshed."));return true;
        }
        if(args[0].equalsIgnoreCase("reload")){reloadConfig();sender.sendMessage(tr("Configuración recargada.", "Configuration reloaded."));return true;}
        if(args.length<2 || !NAMES.containsKey(args[1].toLowerCase(Locale.ROOT))) {sender.sendMessage(tr("Uso: /psenchant <give|apply> <id> [nivel 1-5] [jugador]", "Usage: /psenchant <give|apply> <id> [level 1-5] [player]"));return true;}
        String id=args[1].toLowerCase(Locale.ROOT);
        int requestedLevel=1;int playerArg=2;
        if(args.length>=3) try {requestedLevel=Integer.parseInt(args[2]);playerArg=3;} catch(NumberFormatException ignored) {}
        if(requestedLevel<1 || requestedLevel>5) {sender.sendMessage(tr("El nivel debe estar entre 1 y 5.", "Level must be between 1 and 5."));return true;}
        Player target=args.length>playerArg?Bukkit.getPlayerExact(args[playerArg]):sender instanceof Player p?p:null;
        if(target==null){sender.sendMessage(tr("Jugador no encontrado.", "Player not found."));return true;}
        if(args[0].equalsIgnoreCase("give"))target.getInventory().addItem(book(id,requestedLevel));
        else if(args[0].equalsIgnoreCase("apply")) {
            ItemStack held=target.getInventory().getItemInMainHand();
            if(held.getType().isAir() || !compatible(held.getType(),id)){sender.sendMessage(tr("Debe sostener un objeto.", "Hold a compatible item."));return true;}
            target.getInventory().setItemInMainHand(apply(held,id,requestedLevel));
        } else return false;
        sender.sendMessage(tr("Encantamiento ", "Enchantment ")+enchantName(id)+tr(" entregado a ", " given to ")+target.getName());return true;
    }
}
