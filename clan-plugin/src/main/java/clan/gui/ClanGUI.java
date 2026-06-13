package clan.gui;

import clan.altar.AltarManager;
import clan.altar.model.AltarBlueprint;
import clan.altar.model.AltarInstance;
import clan.manager.ClanManager;
import clan.manager.ConfigManager;
import clan.model.Clan;
import clan.model.ClanFlag;
import clan.model.ClanMember;
import clan.model.Role;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;
import java.util.stream.Collectors;

public class ClanGUI implements InventoryHolder {

    /** Тип открытого меню. Хранится в холдере, чтобы слушатель не угадывал меню по тексту заголовка. */
    public enum MenuType { MAIN, LEVEL_UP, MEMBERS, FLAGS, DEPOSIT, TRANSFER, ALTAR, ALTAR_LIST }

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final ClanManager clanManager;
    private final ConfigManager configManager;
    private final Player player;
    private final Clan clan;
    private Inventory inventory;
    private MenuType menuType;

    public ClanGUI(ClanManager clanManager, ConfigManager configManager, Player player, Clan clan) {
        this.clanManager = clanManager;
        this.configManager = configManager;
        this.player = player;
        this.clan = clan;
    }

    // ─── Градиентные цвета ─────────────────────────────────────

    private static final String GRAD_GOLD = "<gradient:#FFD700:#FFA500>";
    private static final String GRAD_GREEN = "<gradient:#55FF55:#00AA00>";
    private static final String GRAD_AQUA = "<gradient:#55FFFF:#00AAAA>";
    private static final String GRAD_RED = "<gradient:#FF5555:#AA0000>";
    private static final String GRAD_PURPLE = "<gradient:#FF55FF:#AA00AA>";
    private static final String GRAD_WHITE = "<gradient:#FFFFFF:#AAAAAA>";
    private static final String GRAD_ALTAR = "<gradient:#FF55FF:#5555FF>";

    // ─── Главное меню ─────────────────────────────────────────

    public void openMainMenu() {
        this.menuType = MenuType.MAIN;
        this.inventory = Bukkit.createInventory(this, 45, mm.deserialize(
                GRAD_GOLD + "Меню клана</gradient> <dark_gray>| <yellow>" + clan.getName()));

        fillFrame();

        ClanMember self = clan.getMember(player.getUniqueId());
        boolean isLeader = clan.isLeader(player.getUniqueId());
        boolean canManage = self != null && self.getRole().hasAccess(Role.CO_LEADER);

        // ─ Информация ─
        inventory.setItem(2, info(Material.NAME_TAG, GRAD_GOLD + "Название</gradient>",
                "<yellow>" + clan.getName()));
        inventory.setItem(3, info(Material.PAPER, GRAD_GOLD + "Тег</gradient>",
                "<yellow>" + clan.getTag()));
        inventory.setItem(4, info(Material.EXPERIENCE_BOTTLE, GRAD_GOLD + "Уровень</gradient>",
                "<yellow>" + clan.getLevel() + " <gray>/ <yellow>" + configManager.getMaxLevel()));
        inventory.setItem(5, info(Material.GREEN_DYE, GRAD_GREEN + "Опыт (XP)</gradient>",
                "<yellow>" + clan.getXp()));
        inventory.setItem(6, info(Material.GOLD_INGOT, GRAD_GOLD + "Баланс</gradient>",
                "<yellow>" + String.format("%.2f", clan.getBalance())));

        int online = clanManager.getOnlineCount(clan);
        inventory.setItem(0, info(Material.PLAYER_HEAD, GRAD_AQUA + "Участники</gradient>",
                "<aqua>Онлайн: <yellow>" + online + " <gray>/ <yellow>" + clan.getMembers().size()));

        // ─ Кнопки действий (20-24) ─
        inventory.setItem(20, btn(Material.DIAMOND_SWORD, GRAD_GREEN +"> Прокачка",
                "<gray>Повысить уровень клана"));
        inventory.setItem(22, btn(Material.PLAYER_HEAD, GRAD_AQUA +"> Участники",
                "<gray>Управление участниками клана"));
        inventory.setItem(24, btn(Material.REDSTONE_TORCH, GRAD_PURPLE +"> Флаги",
                "<gray>Настройка флагов клана"));

        // ─ Алтарь (отдельная строка) ─
        inventory.setItem(13, btn(Material.BEACON, GRAD_ALTAR +"> Алтарь клана",
                "<gray>Постройка и активация алтаря"));

        // ─ Кнопки управления (29-33) ─
        inventory.setItem(29, btn(Material.CHEST, GRAD_GOLD +"> Депозит",
                "<gray>Пополнить баланс клана"));

        if (canManage) {
            inventory.setItem(31, btn(Material.ANVIL, GRAD_WHITE +"> Переименовать",
                    "<gray>Изменить название клана"));
        }

        if (isLeader) {
            inventory.setItem(33, btn(Material.WITHER_SKELETON_SKULL, GRAD_RED +"> Расформировать",
                    "<red>Удалить клан навсегда"));
        } else if (self != null) {
            inventory.setItem(33, btn(Material.BARRIER, GRAD_RED +"> Покинуть клан",
                    "<gray>Выйти из клана"));
        }

        // ─ Описание ─
        inventory.setItem(38, info(Material.BOOK, GRAD_GOLD +"Описание",
                clan.getDescription().isEmpty() ? "<gray>Нет описания" : "<yellow>" + clan.getDescription()));

        // ─ Дата создания ─
        inventory.setItem(40, info(Material.CLOCK, GRAD_GOLD +"Создан",
                "<gray>" + new Date(clan.getCreatedAt()).toLocaleString()));

        if (isLeader) {
            inventory.setItem(42, btn(Material.GOLDEN_APPLE, GRAD_GOLD + "> Передать лидерство",
                    "<gray>Назначить нового лидера клана"));
        }

        player.openInventory(inventory);
    }

    // ─── Меню прокачки ────────────────────────────────────────

    public void openLevelUpMenu() {
        this.menuType = MenuType.LEVEL_UP;
        this.inventory = Bukkit.createInventory(this, 27, mm.deserialize(
                GRAD_GREEN + "Прокачка клана</gradient> <dark_gray>| <yellow>" + clan.getName()));

        fillFrame();

        int nextLevel = clan.getLevel() + 1;
        ConfigManager.LevelConfig lc = configManager.getLevelConfig(nextLevel);

        // Текущий уровень
        inventory.setItem(10, info(Material.EXPERIENCE_BOTTLE, GRAD_GOLD + "Текущий уровень</gradient>",
                "<yellow>" + clan.getLevel(),
                "<gray>Участников: <yellow>" + clan.getMembers().size() + " <gray>/ <yellow>" + configManager.getMaxMembersForLevel(clan.getLevel()),
                "<gray>XP: <yellow>" + clan.getXp(),
                "<gray>Баланс: <yellow>" + String.format("%.2f", clan.getBalance())));

        if (lc != null) {
            boolean xpOk = clan.getXp() >= lc.xpRequired();
            boolean moneyOk = clan.getBalance() >= lc.moneyRequired();

            List<String> req = new ArrayList<>();
            req.add("<gray>Участников: <yellow>" + lc.maxMembers());
            req.add((xpOk ? GRAD_GREEN : GRAD_RED) + "XP: " + clan.getXp() + "/" + lc.xpRequired() + "</gradient>");
            req.add((moneyOk ? GRAD_GREEN : GRAD_RED) + "Монет: " + String.format("%.0f", clan.getBalance()) + "/" + String.format("%.0f", lc.moneyRequired()) + "</gradient>");
            if (lc.buffs() != null && !lc.buffs().isEmpty()) {
                req.add("");
                req.add(GRAD_GOLD + "Баффы:");
                for (String b : lc.buffs()) req.add(GRAD_GREEN + "✦ " + b);
            }
            inventory.setItem(12, info(Material.GREEN_DYE, GRAD_GOLD + "Уровень " + nextLevel + "</gradient>", req.toArray(new String[0])));

            if (xpOk && moneyOk) {
                inventory.setItem(14, btn(Material.DIAMOND, GRAD_GREEN + "Улучшить!</gradient>",
                        "<gray>Нажмите для повышения уровня"));
            } else {
                inventory.setItem(14, btn(Material.REDSTONE, GRAD_RED + "Недостаточно ресурсов</gradient>",
                        "<gray>Нужно больше XP или монет"));
            }
        } else {
            inventory.setItem(13, info(Material.NETHER_STAR, GRAD_GOLD + "Максимальный уровень!",
                    "<green>Ваш клан достиг предела"));
        }

        inventory.setItem(22, btn(Material.ARROW, "<gray>Назад"));
        player.openInventory(inventory);
    }

    // ─── Меню участников ──────────────────────────────────────

    public void openMembersMenu() {
        this.menuType = MenuType.MEMBERS;
        this.inventory = Bukkit.createInventory(this, 54, mm.deserialize(
                GRAD_AQUA + "Участники</gradient> <dark_gray>| <yellow>" + clan.getName()));

        fillFrame();

        ClanMember self = clan.getMember(player.getUniqueId());
        boolean canManage = self != null && self.getRole().hasAccess(Role.CO_LEADER);

        int slot = 9;
        for (ClanMember member : clan.getMembers().values()) {
            if (slot >= 54) break;

            String roleColor = switch (member.getRole()) {
                case LEADER -> GRAD_GOLD;
                case CO_LEADER -> GRAD_AQUA;
                case VETERAN -> GRAD_GREEN;
                case MEMBER -> "<gray>";
            };

            List<String> lore = new ArrayList<>();
            lore.add(roleColor + member.getRole().getDisplayName());
            lore.add("<gray>В клане с: <yellow>" + new Date(member.getJoinedAt()).toLocaleString());
            Player online = Bukkit.getPlayer(member.getUuid());
            lore.add(online != null ? GRAD_GREEN + "Онлайн" : GRAD_RED + "Оффлайн");

            if (canManage && !member.getUuid().equals(player.getUniqueId())) {
                if (member.getRole().getPriority() < self.getRole().getPriority()) {
                    lore.add("");
                    if (member.getRole() != Role.LEADER) {
                        lore.add(GRAD_GREEN + "ЛКМ: Повысить");
                        lore.add(GRAD_RED + "ПКМ: Понизить");
                    }
                    lore.add(GRAD_RED + "SHIFT+ПКМ: Кикнуть");
                }
            }
            if (clan.isLeader(player.getUniqueId()) && member.getRole() != Role.LEADER) {
                lore.add("");
                lore.add(GRAD_GOLD + "Средняя ПКМ: Сделать лидером");
            }

            inventory.setItem(slot, playerHead(member.getName(),
                    roleColor + "[" + member.getRole().getDisplayName() + "] <yellow>" + member.getName(),
                    lore.toArray(new String[0])));
            slot++;
        }

        inventory.setItem(49, btn(Material.ARROW, "<gray>Назад"));
        player.openInventory(inventory);
    }

    // ─── Меню флагов ──────────────────────────────────────────

    public void openFlagsMenu() {
        this.menuType = MenuType.FLAGS;
        this.inventory = Bukkit.createInventory(this, 27, mm.deserialize(
                GRAD_PURPLE + "Флаги клана</gradient> <dark_gray>| <yellow>" + clan.getName()));

        fillFrame();

        int slot = 10;
        for (ConfigManager.FlagConfig fc : configManager.getAvailableFlags()) {
            if (slot > 16) break;
            ClanFlag flag = ClanFlag.fromKey(fc.key());
            if (flag == null) continue;

            boolean enabled = clan.isFlagEnabled(flag);
            Material mat = enabled ? Material.LIME_DYE : Material.GRAY_DYE;
            String status = enabled ? GRAD_GREEN + "Включён" : GRAD_RED + "Выключен";

            inventory.setItem(slot, btn(mat, fc.name() + " — " + status + "</gradient>",
                    fc.description(),
                    "",
                    "<gray>Нажмите, чтобы " + (enabled ? "выключить" : "включить")));
            slot++;
        }

        inventory.setItem(22, btn(Material.ARROW, "<gray>Назад"));
        player.openInventory(inventory);
    }

    // ─── Меню депозита ────────────────────────────────────────

    public void openDepositMenu() {
        this.menuType = MenuType.DEPOSIT;
        this.inventory = Bukkit.createInventory(this, 27, mm.deserialize(
                GRAD_GOLD + "Депозит</gradient> <dark_gray>| <yellow>" + clan.getName()));

        fillFrame();

        inventory.setItem(11, btn(Material.GOLD_NUGGET, "<gold>100",
                "<gray>Пополнить на 100 монет"));
        inventory.setItem(12, btn(Material.GOLD_INGOT, "<gold>500",
                "<gray>Пополнить на 500 монет"));
        inventory.setItem(13, btn(Material.GOLD_BLOCK, "<gold>1000",
                "<gray>Пополнить на 1000 монет"));
        inventory.setItem(14, btn(Material.DIAMOND, GRAD_AQUA + "5000",
                "<gray>Пополнить на 5000 монет"));
        inventory.setItem(15, btn(Material.EMERALD_BLOCK, GRAD_GREEN + "10000",
                "<gray>Пополнить на 10000 монет"));

        inventory.setItem(22, btn(Material.ARROW, "<gray>Назад"));
        player.openInventory(inventory);
    }

    // ─── Меню смены лидера ────────────────────────────────────

    public void openTransferMenu() {
        this.menuType = MenuType.TRANSFER;
        this.inventory = Bukkit.createInventory(this, 54, mm.deserialize(
                GRAD_GOLD + "Назначить лидера</gradient> <dark_gray>| <yellow>" + clan.getName()));

        fillFrame();

        int slot = 9;
        for (ClanMember member : clan.getMembers().values()) {
            if (slot >= 54) break;
            if (member.getRole() == Role.LEADER) continue;

            inventory.setItem(slot, playerHead(member.getName(),
                    "<yellow>" + member.getName(),
                    "<gray>Роль: " + member.getRole().getDisplayName(),
                    "",
                    GRAD_GOLD + "Нажмите, чтобы назначить лидером"));
            slot++;
        }

        inventory.setItem(49, btn(Material.ARROW, "<gray>Назад"));
        player.openInventory(inventory);
    }

    // ─── Меню алтаря ──────────────────────────────────────────

    public void openAltarMenu(AltarManager altarManager) {
        this.menuType = MenuType.ALTAR;
        this.inventory = Bukkit.createInventory(this, 36, mm.deserialize(
                GRAD_ALTAR + "Алтарь клана</gradient> <dark_gray>| <yellow>" + clan.getName()));

        fillFrame();

        int clanLevel = clan.getLevel();
        int limit = altarManager.getAltarLimit(clanLevel);
        int current = altarManager.getClanAltarCount(clan.getId());
        boolean canBuy = current < limit;

        NamespacedKey bpKey = new NamespacedKey(clanManager.getDatabase().getPlugin(), "blueprint_id");

        // Показываем все доступные чертежи
        int slot = 10;
        for (AltarBlueprint bp : altarManager.getBlueprints()) {
            if (slot > 16 && slot < 19) slot = 19;
            if (slot > 25) break;

            boolean levelOk = clanLevel >= bp.level();
            List<String> lore = new ArrayList<>();
            lore.add("<gray>Требуемый уровень клана: " + (levelOk ? GRAD_GREEN : GRAD_RED) + bp.level());
            lore.add("<gray>Цена: <gold>" + String.format("%.0f", altarManager.getCorePrice()) + " <gray>(баланс клана)");
            lore.add("");
            if (!levelOk) {
                lore.add("<red>Ваш уровень клана слишком низок!");
            } else if (!canBuy) {
                lore.add("<red>Лимит алтарей исчерпан (" + current + "/" + limit + ")");
            } else {
                lore.add("<green>Нажмите, чтобы купить ядро");
            }

            inventory.setItem(slot++, btn(altarManager.getCoreItemMaterial(),
                    GRAD_ALTAR + bp.displayName() + "</gradient>",
                    bpKey, bp.id(),
                    lore.toArray(new String[0])));
        }

        // Общая информация
        inventory.setItem(31, info(Material.BOOK, GRAD_GOLD + "Информация",
                "<gray>Баланс клана: <yellow>" + String.format("%.0f", clan.getBalance()),
                "<gray>Лимит алтарей: <yellow>" + current + "<gray>/" + "<yellow>" + limit
                        + " <dark_gray>(уровень " + clanLevel + ")"));

        // Список алтарей (если есть)
        List<AltarInstance> altars = altarManager.getClanAltarList(clan.getId());
        if (!altars.isEmpty()) {
            inventory.setItem(22, info(Material.PAPER, GRAD_ALTAR + "Ваши алтари", buildAltarLines(altars)));
        } else {
            inventory.setItem(22, info(Material.PAPER, GRAD_ALTAR + "Как построить",
                    "<gray>1. Купите ядро нужного типа выше",
                    "<gray>2. ПКМ по земле — установите ядро",
                    "<gray>3. Стройте по цветным партиклам",
                    "<gray>4. Встаньте на ядро и подождите 5 сек",
                    "",
                    "<gray>SHIFT+ПКМ по ядру — убрать алтарь"));
        }

        inventory.setItem(31, btn(Material.ARROW, "<gray>Назад"));
        player.openInventory(inventory);
    }

    /**
     * Строит строки лора для кнопки «Ваши алтари»: координаты, мир, статус каждого.
     * SHIFT+ПКМ по ядру в мире убирает алтарь.
     */
    private String[] buildAltarLines(List<AltarInstance> altars) {
        List<String> lines = new ArrayList<>();
        int i = 1;
        for (AltarInstance a : altars) {
            org.bukkit.Location c = a.core();
            String world = c.getWorld() != null ? c.getWorld().getName() : "?";
            String status = a.isActivated()
                    ? "<green>Активирован"
                    : ("<yellow>" + a.placedCount() + "<gray>/" + a.totalCount() + " блоков");
            lines.add("<gray>#" + i + " <white>" + c.getBlockX() + ", " + c.getBlockY() + ", "
                    + c.getBlockZ() + " <dark_gray>| <aqua>" + world);
            lines.add("   " + status);
            i++;
        }
        lines.add("");
        lines.add("<gray>SHIFT+ПКМ по ядру — убрать алтарь");
        return lines.toArray(new String[0]);
    }

    // ─── Хелперы ──────────────────────────────────────────────

    private String noItalic(String s) {
        return "<italic:false>" + s;
    }

    private ItemStack info(Material mat, String title, String... lines) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(mm.deserialize(noItalic(title)));
        List<Component> lore = Arrays.stream(lines).map(l -> mm.deserialize(noItalic(l))).collect(Collectors.toList());
        meta.lore(lore);
        if (mat == Material.PLAYER_HEAD && meta instanceof SkullMeta sm) sm.setOwningPlayer(player);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack btn(Material mat, String title, String... lines) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(mm.deserialize(noItalic(title)));
        if (lines.length > 0) {
            meta.lore(Arrays.stream(lines).map(l -> mm.deserialize(noItalic(l))).collect(Collectors.toList()));
        }
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack btn(Material mat, String title, NamespacedKey key, String value, String... lines) {
        ItemStack item = btn(mat, title, lines);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, value);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack playerHead(String name, String title, String... lines) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        meta.displayName(mm.deserialize(noItalic(title)));
        if (lines.length > 0) {
            meta.lore(Arrays.stream(lines).map(l -> mm.deserialize(noItalic(l))).collect(Collectors.toList()));
        }
        meta.setOwningPlayer(Bukkit.getOfflinePlayerIfCached(name));
        item.setItemMeta(meta);
        return item;
    }

    private void fillFrame() {
        ItemStack border = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta m = border.getItemMeta();
        m.displayName(Component.empty());
        border.setItemMeta(m);

        int size = inventory.getSize();
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) {
                inventory.setItem(i, border);
            }
        }
    }

    @Override
    public Inventory getInventory() { return inventory; }

    // ─── Геттеры для слушателя ────────────────────────────────

    public Clan getClan() { return clan; }
    public Player getPlayer() { return player; }
    public MenuType getMenuType() { return menuType; }
}
