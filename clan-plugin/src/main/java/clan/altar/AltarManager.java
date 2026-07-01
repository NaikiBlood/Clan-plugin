package clan.altar;

import clan.altar.model.AltarBlueprint;
import clan.altar.model.AltarData;
import clan.altar.model.AltarInstance;
import clan.altar.model.RelativeBlock;
import clan.database.DatabaseManager;
import clan.manager.ClanManager;
import clan.manager.ConfigManager;
import clan.model.Clan;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Логика системы алтарей: загрузка чертежей из YAML, предмет-«ядро»,
 * установка ядра, проекция партиклами и список недостающих блоков.
 *
 * <p>Поддерживает несколько алтарей на клан (лимит по уровню).
 */
public final class AltarManager {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private static final int PARTICLE_PERIOD_TICKS = 8;     // рендер проекции ~2.5 раза/сек
    private static final int ACTIVATION_PERIOD_TICKS = 20;  // проверка стояния на ядре раз/сек
    private static final double PROJECTION_RADIUS = 15.0;

    /** Сколько секунд нужно простоять на ядре для активации. */
    public static final int ACTIVATION_SECONDS = 5;

    /** Результат покупки ядра — для аккуратных сообщений в GUI. */
    public enum BuyResult { OK, NO_MONEY, LIMIT_REACHED, INVENTORY_FULL }

    private final JavaPlugin plugin;
    private final ClanManager clanManager;
    private final ConfigManager configManager;
    private final DatabaseManager database;

    /** Метка предмета-ядра в PersistentDataContainer. */
    private final NamespacedKey coreKey;
    private final NamespacedKey blueprintKey;

    /** Чертежи по id. */
    private final Map<String, AltarBlueprint> blueprints = new HashMap<>();

    /** Алтари с активной проекцией, ключ — {@link AltarInstance#key()}. */
    private final Map<String, AltarInstance> projecting = new ConcurrentHashMap<>();

    /**
     * Все алтари по id клана. Один клан может иметь несколько алтарей.
     * Ключ — id клана, значение — список его алтарей.
     */
    private final Map<Integer, List<AltarInstance>> altarsByClan = new ConcurrentHashMap<>();

    /** Активные призывы к оружию (clanId -> Location алтаря). */
    private final Map<Integer, Location> activeCalls = new ConcurrentHashMap<>();

    /** Время последнего призыва (clanId -> timestamp) для КД. */
    private final Map<Integer, Long> callCooldowns = new ConcurrentHashMap<>();
    
    private static final long CTA_COOLDOWN_MS = 60_000; // 60 секунд КД
    private static final long CTA_DURATION_MS = 30_000; // 30 секунд окно для ТП

    // ─── Точки выхода червоточин ──────────────────────────────────────────
    /** Точки выхода червоточин: clanId → Location назначения. */
    private final Map<Integer, Location> wormholeTargets = new ConcurrentHashMap<>();

    // ─── Настройки предмета-ядра (из altars.yml: core_item) ──────────────────
    private Material coreItemMaterial = Material.GLOWSTONE_DUST;
    private String coreItemName = "<gradient:#FF55FF:#5555FF>Ядро Алтаря</gradient>";
    private double corePrice = 5000.0;
    private String coreBlueprintId = "basic";

    /** Лимит алтарей по-умолчанию на уровень (level → maxAltars). */
    private final Map<Integer, Integer> altarLimitsByLevel = new LinkedHashMap<>();

    private AltarParticleTask particleTask;
    private AltarActivationTask activationTask;

    public AltarManager(JavaPlugin plugin, ClanManager clanManager, ConfigManager configManager) {
        this.plugin = plugin;
        this.clanManager = clanManager;
        this.configManager = configManager;
        this.database = clanManager.getDatabase();
        this.coreKey = new NamespacedKey(plugin, "altar_core");
        this.blueprintKey = new NamespacedKey(plugin, "altar_blueprint");
    }

    // ─── Жизненный цикл ───────────────────────────────────────────────────────

    public void enable() {
        loadBlueprints();
        loadAltars();
        this.particleTask = new AltarParticleTask(this, PROJECTION_RADIUS);
        particleTask.runTaskTimer(plugin, 0L, PARTICLE_PERIOD_TICKS);
        this.activationTask = new AltarActivationTask(this, clanManager);
        activationTask.runTaskTimer(plugin, 0L, ACTIVATION_PERIOD_TICKS);
    }

    public void disable() {
        if (particleTask != null) particleTask.cancel();
        if (activationTask != null) activationTask.cancel();
        projecting.clear();
        altarsByClan.clear();
        wormholeTargets.clear();
    }

    // ─── Загрузка схем из YAML ────────────────────────────────────────────────

    public void loadBlueprints() {
        blueprints.clear();
        altarLimitsByLevel.clear();

        File file = new File(plugin.getDataFolder(), "altars.yml");
        if (!file.exists()) {
            plugin.saveResource("altars.yml", false);
        }
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        // Настройки предмета-ядра
        coreItemMaterial = parseMaterial(cfg.getString("core_item.material"), Material.GLOWSTONE_DUST, "core_item", "material");
        coreItemName = cfg.getString("core_item.name", coreItemName);
        corePrice = cfg.getDouble("core_item.price", corePrice);
        coreBlueprintId = cfg.getString("core_item.blueprint", coreBlueprintId);

        // Лимиты алтарей по уровням (altar_limits.N: maxCount)
        if (cfg.isConfigurationSection("altar_limits")) {
            for (String key : cfg.getConfigurationSection("altar_limits").getKeys(false)) {
                try {
                    int level = Integer.parseInt(key);
                    int limit = cfg.getInt("altar_limits." + key, 1);
                    altarLimitsByLevel.put(level, limit);
                } catch (NumberFormatException ex) {
                    plugin.getLogger().warning("[Altars] altar_limits: неверный ключ '" + key + "'");
                }
            }
        }
        // Если лимиты не заданы, ставим дефолт: 1 всегда
        if (altarLimitsByLevel.isEmpty()) {
            altarLimitsByLevel.put(1, 1);
        }

        if (!cfg.isConfigurationSection("altars")) {
            plugin.getLogger().warning("[Altars] Секция 'altars' не найдена в altars.yml");
            return;
        }

        for (String id : cfg.getConfigurationSection("altars").getKeys(false)) {
            String base = "altars." + id + ".";
            String displayName = cfg.getString(base + "display_name", id);
            int level = cfg.getInt(base + "level", 1);
            Material coreMaterial = parseMaterial(cfg.getString(base + "core_material"), Material.BEACON, id, "core_material");

            List<RelativeBlock> blocks = new ArrayList<>();
            for (Map<?, ?> raw : cfg.getMapList(base + "relative_blocks")) {
                RelativeBlock rb = parseRelativeBlock(raw, id);
                if (rb != null) blocks.add(rb);
            }

            if (blocks.isEmpty()) {
                plugin.getLogger().warning("[Altars] Чертёж '" + id + "' не содержит relative_blocks — пропущен");
                continue;
            }

            blueprints.put(id, new AltarBlueprint(id, displayName, level, coreMaterial, blocks));
            plugin.getLogger().info("[Altars] Загружен чертёж '" + id + "' (" + blocks.size() + " блоков)");
        }
    }

    private RelativeBlock parseRelativeBlock(Map<?, ?> raw, String altarId) {
        try {
            @SuppressWarnings("unchecked")
            List<Number> offset = (List<Number>) raw.get("offset");
            if (offset == null || offset.size() != 3) {
                plugin.getLogger().warning("[Altars] '" + altarId + "': offset должен быть [x, y, z]");
                return null;
            }
            int dx = offset.get(0).intValue();
            int dy = offset.get(1).intValue();
            int dz = offset.get(2).intValue();

            Material material = parseMaterial(asString(raw.get("material")), null, altarId, "material");
            if (material == null) return null;

            Color color = parseColor(asString(raw.get("particle_color")));

            String colorName = asString(raw.get("color_name"));
            if (colorName == null || colorName.isBlank()) colorName = nearestColorName(color);

            String displayName = asString(raw.get("display_name"));
            if (displayName == null || displayName.isBlank()) displayName = prettify(material);

            return new RelativeBlock(dx, dy, dz, material, color, colorName, displayName);
        } catch (ClassCastException ex) {
            plugin.getLogger().warning("[Altars] '" + altarId + "': ошибка формата relative_blocks — " + ex.getMessage());
            return null;
        }
    }

    // ─── Загрузка алтарей из БД ───────────────────────────────────────────────

    /**
     * Восстанавливает алтари из БД в память при старте плагина.
     */
    public void loadAltars() {
        int loaded = 0;
        for (AltarData data : database.loadAllAltars()) {
            AltarBlueprint bp = blueprints.get(data.blueprintId());
            if (bp == null) {
                plugin.getLogger().warning("[Altars] Чертёж '" + data.blueprintId()
                        + "' для алтаря клана " + data.clanId() + " не найден — алтарь пропущен");
                continue;
            }
            World world = Bukkit.getWorld(data.world());
            if (world == null) {
                plugin.getLogger().warning("[Altars] Мир '" + data.world()
                        + "' для алтаря клана " + data.clanId() + " не загружен — алтарь пропущен");
                continue;
            }
            Location core = new Location(world, data.x(), data.y(), data.z());
            AltarInstance altar = new AltarInstance(data.id(), data.clanId(), core, bp);
            altar.setActivated(data.activated());
            addToMap(altar);
            if (!data.activated()) startProjection(altar);
            loaded++;
        }
        plugin.getLogger().info("[Altars] Загружено алтарей: " + loaded);
    }

    /** Преобразует экземпляр алтаря в «сырую» строку для БД. */
    private static AltarData toData(AltarInstance altar) {
        Location c = altar.core();
        return new AltarData(altar.id(), altar.clanId(), c.getWorld().getName(),
                c.getBlockX(), c.getBlockY(), c.getBlockZ(),
                altar.blueprint().id(), altar.isActivated());
    }

    // ─── Предмет-ядро ────────────────────────────────────────────────────────

    /** Создаёт предмет-«заготовку» ядра для конкретного чертежа. */
    public ItemStack createCoreItem(AltarBlueprint bp, int amount) {
        ItemStack item = new ItemStack(coreItemMaterial, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(mm.deserialize("<italic:false>" + bp.displayName()));
        meta.lore(List.of(
                mm.deserialize("<italic:false><gray>ПКМ по земле — установить ядро алтаря"),
                mm.deserialize("<italic:false><gray>Тип: <yellow>" + bp.displayName()),
                mm.deserialize("<italic:false><gray>Затем встаньте на ядро и подождите "
                        + ACTIVATION_SECONDS + " сек"),
                mm.deserialize("<italic:false><gray>SHIFT+ПКМ по ядру — убрать алтарь")
        ));
        meta.getPersistentDataContainer().set(coreKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(blueprintKey, PersistentDataType.STRING, bp.id());
        item.setItemMeta(meta);
        return item;
    }

    /** @deprecated Use {@link #createCoreItem(AltarBlueprint, int)} */
    @Deprecated
    public ItemStack createCoreItem(int amount) {
        AltarBlueprint bp = blueprints.get(coreBlueprintId);
        if (bp == null && !blueprints.isEmpty()) {
            bp = blueprints.values().iterator().next();
        }
        if (bp == null) {
            plugin.getLogger().severe("[Altars] No blueprints loaded, cannot create core item");
            return new ItemStack(coreItemMaterial, amount);
        }
        return createCoreItem(bp, amount);
    }

    /** Является ли предмет ядром алтаря (по метке PDC). */
    public boolean isCoreItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer()
                .has(coreKey, PersistentDataType.BYTE);
    }

    /** Получает ID чертежа из предмета. */
    public String getBlueprintFromItem(ItemStack item) {
        if (!isCoreItem(item)) return null;
        return item.getItemMeta().getPersistentDataContainer()
                .get(blueprintKey, PersistentDataType.STRING);
    }

    // ─── Покупка ──────────────────────────────────────────────────────────────

    /** Покупает ядро за баланс клана и выдаёт предмет игроку. */
    public BuyResult buyCore(Player player, Clan clan, String blueprintId) {
        int limit = getAltarLimit(clan.getLevel());
        int current = getClanAltarCount(clan.getId());
        if (current >= limit) return BuyResult.LIMIT_REACHED;
        if (clan.getBalance() < corePrice) return BuyResult.NO_MONEY;
        if (player.getInventory().firstEmpty() == -1) return BuyResult.INVENTORY_FULL;

        AltarBlueprint bp = blueprints.get(blueprintId);
        if (bp == null) return BuyResult.LIMIT_REACHED; // Не должен случаться

        if (!clanManager.withdraw(clan, corePrice)) return BuyResult.NO_MONEY;
        player.getInventory().addItem(createCoreItem(bp, 1));
        return BuyResult.OK;
    }

    // ─── Установка ядра ─────────────────────────────────────────────────────────

    /**
     * Ставит ядро алтаря в мире и запускает проекцию.
     *
     * @param target блок, на месте которого появится ядро
     * @return созданный экземпляр или null при ошибке
     */
    public AltarInstance placeCore(Player player, Clan clan, Block target, AltarBlueprint bp) {
        int limit = getAltarLimit(clan.getLevel());
        int current = getClanAltarCount(clan.getId());
        if (current >= limit) return null;

        if (bp == null) {
            plugin.getLogger().warning("[Altars] Попытка установить ядро без чертежа");
            return null;
        }

        target.setType(bp.coreMaterial());
        // id=-1 — будет заполнен после INSERT
        AltarInstance altar = new AltarInstance(-1, clan.getId(), target.getLocation(), bp);
        int newId = database.insertAltar(toData(altar));
        if (newId <= 0) {
            plugin.getLogger().warning("[Altars] Не удалось сохранить алтарь в БД");
            target.setType(Material.AIR);
            return null;
        }
        altar.setId(newId);
        addToMap(altar);
        startProjection(altar);
        sendMissingBlocks(player, altar);
        return altar;
    }

    /** @deprecated Use {@link #placeCore(Player, Clan, Block, AltarBlueprint)} */
    @Deprecated
    public AltarInstance placeCore(Player player, Clan clan, Block target) {
        return placeCore(player, clan, target, blueprints.get(coreBlueprintId));
    }


    /**
     * Удаляет алтарь из мира, памяти и БД (Shift+ПКМ лидера/со-лидера по ядру).
     * Возвращает true если алтарь найден и удалён.
     */
    public boolean removeAltar(AltarInstance altar) {
        // Удаляем блок ядра из мира
        Location core = altar.core();
        World world = core.getWorld();
        if (world != null) {
            world.getBlockAt(core).setType(Material.AIR);
        }
        stopProjection(altar);
        removeFromMap(altar);
        database.deleteAltarById(altar.id());
        return true;
    }

    /** Активирует собранный алтарь: гасит проекцию, помечает активным. */
    public void activate(AltarInstance altar) {
        altar.setActivated(true);
        stopProjection(altar);
        database.updateAltar(toData(altar));
    }

    /** Полностью удаляет все алтари клана из памяти и БД (при роспуске клана). */
    public void removeClanAltars(int clanId) {
        List<AltarInstance> list = altarsByClan.remove(clanId);
        if (list != null) list.forEach(this::stopProjection);
        database.deleteAltarsByClan(clanId);
    }

    /** @deprecated Используйте {@link #removeClanAltars(int)}. */
    @Deprecated
    public void removeClanAltar(int clanId) {
        removeClanAltars(clanId);
    }

    // ─── Реестр ─────────────────────────────────────────────────────────────────

    /** Получить первый (или единственный) алтарь клана. */
    public AltarInstance getClanAltar(int clanId) {
        List<AltarInstance> list = altarsByClan.get(clanId);
        return (list != null && !list.isEmpty()) ? list.get(0) : null;
    }

    /** Получить все алтари клана. */
    public List<AltarInstance> getClanAltarList(int clanId) {
        List<AltarInstance> list = altarsByClan.get(clanId);
        return list != null ? Collections.unmodifiableList(list) : Collections.emptyList();
    }

    /** Количество алтарей клана. */
    public int getClanAltarCount(int clanId) {
        List<AltarInstance> list = altarsByClan.get(clanId);
        return list != null ? list.size() : 0;
    }

    /**
     * Найти алтарь по местоположению ядра (для Shift+ПКМ).
     */
    public AltarInstance findAltarAt(Location loc) {
        for (List<AltarInstance> list : altarsByClan.values()) {
            for (AltarInstance altar : list) {
                if (altar.blueprint().isPart(altar.core(), loc)) {
                    return altar;
                }
            }
        }
        return null;
    }

    /** Все алтари всех кланов (для тасок). */
    public Collection<AltarInstance> getClanAltars() {
        return altarsByClan.values().stream()
                .flatMap(Collection::stream)
                .collect(Collectors.toList());
    }

    public Optional<AltarBlueprint> getBlueprint(String id) {
        return Optional.ofNullable(blueprints.get(id));
    }

    public Collection<AltarBlueprint> getBlueprints() {
        return Collections.unmodifiableCollection(blueprints.values());
    }

    public double getCorePrice() { return corePrice; }
    public Material getCoreItemMaterial() { return coreItemMaterial; }
    public String getCoreItemName() { return coreItemName; }

    /**
     * Максимальное количество алтарей для данного уровня.
     * Ищет наибольший порог ≤ level.
     */
    public int getAltarLimit(int clanLevel) {
        int result = 1;
        for (Map.Entry<Integer, Integer> e : altarLimitsByLevel.entrySet()) {
            if (e.getKey() <= clanLevel) result = e.getValue();
        }
        return result;
    }

    // ─── Управление проекцией ───────────────────────────────────────────────────

    public void startProjection(AltarInstance altar) {
        altar.setProjecting(true);
        projecting.put(altar.key(), altar);
    }

    public void stopProjection(AltarInstance altar) {
        altar.setProjecting(false);
        projecting.remove(altar.key());
    }

    public Collection<AltarInstance> getProjectingAltars() {
        return projecting.values();
    }

    // ─── Call to Arms (Призыв к оружию) ──────────────────────────────────────────

    /**
     * Активирует массовый призыв к алтарю (Call to Arms).
     */
    public void triggerCallToArms(Player leader, AltarInstance altar) {
        int clanId = altar.clanId();
        Clan clan = clanManager.getClanById(clanId);
        if (clan == null) return;

        // Проверка кулдауна
        long now = System.currentTimeMillis();
        long last = callCooldowns.getOrDefault(clanId, 0L);
        if (now - last < CTA_COOLDOWN_MS) {
            long remaining = (CTA_COOLDOWN_MS - (now - last)) / 1000;
            leader.sendMessage(mm.deserialize("<italic:false>" + configManager.getPrefix() 
                    + "<red>Подождите " + remaining + " сек. перед следующим призывом."));
            return;
        }

        activeCalls.put(clanId, altar.core().add(0, 1.5, 0)); // ТП чуть выше ядра
        callCooldowns.put(clanId, now);

        // Сообщение всем в клане
        Component msg = mm.deserialize("<italic:false><gradient:#FF55FF:#5555FF><b>ПРИЗЫВ К ОРУЖИЮ!</b></gradient> "
                + "<gray>Игрок <white>" + leader.getName() + " <gray>созывает всех к алтарю! "
                + "<gradient:#55FF55:#00AA00><click:run_command:'/clan accept-call'><hover:show_text:'<gray>Нажмите для телепортации'><b>[ПРИНЯТЬ]</b></hover></click></gradient>");

        clanManager.getOnlineMembers(clan).forEach(m -> m.sendMessage(msg));

        // Удаление призыва через CTA_DURATION_MS
        Bukkit.getScheduler().runTaskLater(plugin, () -> activeCalls.remove(clanId), CTA_DURATION_MS / 50);
    }

    /**
     * Телепортирует игрока к алтарю, если призыв активен.
     */
    public void acceptCallToArms(Player player) {
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) return;

        Location target = activeCalls.get(clan.getId());
        if (target == null) {
            player.sendMessage(mm.deserialize("<italic:false>" + configManager.getPrefix() 
                    + "<red>Призыв к оружию уже неактивен."));
            return;
        }

        player.teleport(target);
        player.sendMessage(mm.deserialize("<italic:false>" + configManager.getPrefix() 
                + "<green>Вы прибыли на призыв!"));
    }

    // ─── Червоточины (Wormhole Network) ──────────────────────────────────────────

    /**
     * Устанавливает точку выхода червоточины для клана.
     * Игрок может телепортироваться с алтаря на эту точку.
     */
    public void setWormholeTarget(int clanId, Location target, Player player) {
        wormholeTargets.put(clanId, target.clone());
        player.sendMessage(mm.deserialize("<italic:false>" + configManager.getPrefix() 
                + "<gradient:#00FFFF:#800080>Точка червоточины установлена!</gradient>"));
    }

    /**
     * Возвращает точку выхода червоточины для клана, или null.
     */
    public Location getWormholeTarget(int clanId) {
        return wormholeTargets.get(clanId);
    }

    /**
     * Телепортирует игрока через червоточину с алтаря на сохранённую точку выхода.
     */
    public boolean teleportViaWormhole(Player player, int clanId) {
        Location target = wormholeTargets.get(clanId);
        if (target == null) {
            player.sendMessage(mm.deserialize("<italic:false>" + configManager.getPrefix() 
                    + "<red>Точка червоточины не установлена. Нажмите ПКМ по компасу в меню алтаря, чтобы установить её на текущей позиции.</red>"));
            return false;
        }
        player.teleport(target.clone().add(0.5, 0, 0.5));
        player.sendMessage(mm.deserialize("<italic:false>" + configManager.getPrefix() 
                + "<gradient:#00FFFF:#800080>Червоточина перенесла вас в заданную точку!</gradient>"));
        return true;
    }

    // ─── Интерфейс: список недостающих блоков ───────────────────────────────────

    public void sendMissingBlocks(Player player, AltarInstance altar) {
        List<RelativeBlock> missing = altar.findMissing();

        if (missing.isEmpty()) {
            player.sendMessage(mm.deserialize(
                    "<italic:false><gradient:#55FF55:#00AA00>✦ Алтарь собран! Встаньте на ядро и подождите "
                            + ACTIVATION_SECONDS + " сек.</gradient>"));
            return;
        }

        Map<String, int[]> counts = new LinkedHashMap<>();
        Map<String, RelativeBlock> sample = new LinkedHashMap<>();
        for (RelativeBlock rb : missing) {
            String k = rb.material().name() + "|" + rb.colorName();
            counts.computeIfAbsent(k, x -> new int[1])[0]++;
            sample.putIfAbsent(k, rb);
        }

        player.sendMessage(mm.deserialize(
                "<italic:false><gradient:#FFD700:#FFA500>Для постройки алтаря нужно установить:</gradient>"));

        for (Map.Entry<String, RelativeBlock> e : sample.entrySet()) {
            RelativeBlock rb = e.getValue();
            int count = counts.get(e.getKey())[0];
            String hex = toHex(rb.color());
            player.sendMessage(mm.deserialize(
                    "<italic:false><gray>• <white>[" + escape(rb.displayName()) + "]"
                            + (count > 1 ? " <gray>x" + count : "")
                            + " <dark_gray>-> <gray>на место с <" + hex + ">" + escape(rb.colorName())
                            + " <gray>партиклами"));
        }

        player.sendMessage(mm.deserialize(
                "<italic:false><gray>Прогресс: <yellow>" + altar.placedCount() + "<gray>/<yellow>" + altar.totalCount()));
    }

    // ─── Внутренние хелперы реестра ──────────────────────────────────────────────

    private void addToMap(AltarInstance altar) {
        altarsByClan.computeIfAbsent(altar.clanId(), k -> new ArrayList<>()).add(altar);
    }

    private void removeFromMap(AltarInstance altar) {
        List<AltarInstance> list = altarsByClan.get(altar.clanId());
        if (list != null) {
            list.remove(altar);
            if (list.isEmpty()) altarsByClan.remove(altar.clanId());
        }
    }

    // ─── Парсеры / утилиты ──────────────────────────────────────────────────────

    private Material parseMaterial(String name, Material def, String altarId, String field) {
        if (name == null) return def;
        Material m = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
        if (m == null) {
            plugin.getLogger().warning("[Altars] '" + altarId + "': неизвестный материал в " + field + ": " + name);
            return def;
        }
        return m;
    }

    public static Color parseColor(String hex) {
        if (hex == null || hex.isBlank()) return Color.WHITE;
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        try {
            return Color.fromRGB(Integer.parseInt(h, 16));
        } catch (NumberFormatException ex) {
            return Color.WHITE;
        }
    }

    private static String asString(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static String toHex(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    private static String escape(String s) {
        return s.replace("<", "\\\\<");
    }

    private static String prettify(Material m) {
        String[] parts = m.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1)).append(' ');
        }
        return sb.toString().trim();
    }

    private static final Map<String, Color> PALETTE = new LinkedHashMap<>() {{
        put("КРАСНЫМИ", Color.fromRGB(0xFF0000));
        put("ОРАНЖЕВЫМИ", Color.fromRGB(0xFF8000));
        put("ЖЁЛТЫМИ", Color.fromRGB(0xFFFF00));
        put("ЗЕЛЁНЫМИ", Color.fromRGB(0x00FF00));
        put("ГОЛУБЫМИ", Color.fromRGB(0x00FFFF));
        put("СИНИМИ", Color.fromRGB(0x0000FF));
        put("ФИОЛЕТОВЫМИ", Color.fromRGB(0x8000FF));
        put("БЕЛЫМИ", Color.fromRGB(0xFFFFFF));
        put("ЧЁРНЫМИ", Color.fromRGB(0x000000));
    }};

    public static String nearestColorName(Color c) {
        String best = "ЦВЕТНЫМИ";
        long bestDist = Long.MAX_VALUE;
        for (Map.Entry<String, Color> e : PALETTE.entrySet()) {
            Color p = e.getValue();
            long dr = c.getRed() - p.getRed(), dg = c.getGreen() - p.getGreen(), db = c.getBlue() - p.getBlue();
            long dist = dr * dr + dg * dg + db * db;
            if (dist < bestDist) { bestDist = dist; best = e.getKey(); }
        }
        return best;
    }
}