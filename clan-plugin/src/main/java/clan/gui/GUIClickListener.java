package clan.gui;

import clan.altar.AltarManager;
import clan.altar.model.AltarInstance;
import clan.integration.VaultHook;
import clan.manager.ClanManager;
import clan.manager.ConfigManager;
import clan.model.Clan;
import clan.model.ClanFlag;
import clan.model.ClanMember;
import clan.model.Role;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class GUIClickListener implements Listener {

    private final ClanManager clanManager;
    private final ConfigManager configManager;
    private final VaultHook vaultHook;
    private final AltarManager altarManager;
    private static final MiniMessage mm = MiniMessage.miniMessage();

    public GUIClickListener(ClanManager clanManager, ConfigManager configManager, VaultHook vaultHook, AltarManager altarManager) {
        this.clanManager = clanManager;
        this.configManager = configManager;
        this.vaultHook = vaultHook;
        this.altarManager = altarManager;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof ClanGUI gui)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getCurrentItem() == null || event.getClickedInventory() != event.getInventory()) return;

        event.setCancelled(true);

        Clan clan = gui.getClan();
        int slot = event.getSlot();

        // Диспетчеризация по типу меню из холдера, а не по тексту заголовка:
        // градиентный заголовок при сериализации разбивается на по-символьные
        // цветовые теги, поэтому title.contains(...) не работает.
        switch (gui.getMenuType()) {
            case MAIN -> handleMain(player, clan, slot, event);
            case LEVEL_UP -> handleLevelUp(player, clan, slot);
            case MEMBERS -> handleMembers(player, clan, slot, event);
            case FLAGS -> handleFlags(player, clan, slot);
            case DEPOSIT -> handleDeposit(player, clan, slot);
            case TRANSFER -> handleTransfer(player, clan, slot, event);
            case ALTAR -> handleAltar(player, clan, slot, event);
        }
    }

    // ─── Главное меню ─────────────────────────────────────────

    private void handleMain(Player player, Clan clan, int slot, InventoryClickEvent event) {
        switch (slot) {
            case 13 -> new ClanGUI(clanManager, configManager, player, clan).openAltarMenu(altarManager);
            case 20 -> new ClanGUI(clanManager, configManager, player, clan).openLevelUpMenu();
            case 22 -> new ClanGUI(clanManager, configManager, player, clan).openMembersMenu();
            case 24 -> new ClanGUI(clanManager, configManager, player, clan).openFlagsMenu();
            case 29 -> new ClanGUI(clanManager, configManager, player, clan).openDepositMenu();
            case 31 -> {
                player.closeInventory();
                send(player, configManager.getMessage("prefix")
                        + "<gold>Введите новое название в чат (или <red>отмена</red>):");
            }
            case 33 -> {
                if (clan.isLeader(player.getUniqueId())) {
                    player.closeInventory();
                    clanManager.deleteClan(clan);
                    send(player, configManager.getMessage("prefix")
                            + configManager.getMessage("clan-deleted").replace("{name}", clan.getName()));
                } else {
                    clanManager.leaveClan(clan, player.getUniqueId());
                    clanManager.removeBuffEffects(player);
                    send(player, configManager.getMessage("prefix")
                            + configManager.getMessage("left-clan"));
                }
            }
            case 42 -> {
                if (clan.isLeader(player.getUniqueId())) {
                    new ClanGUI(clanManager, configManager, player, clan).openTransferMenu();
                }
            }
        }
    }

    // ─── Прокачка ─────────────────────────────────────────────

    private void handleLevelUp(Player player, Clan clan, int slot) {
        if (slot == 14) {
            boolean ok = clanManager.tryLevelUp(clan);
            if (ok) {
                send(player, configManager.getMessage("prefix")
                        + configManager.getMessage("level-up").replace("{level}", String.valueOf(clan.getLevel())));
            } else {
                send(player, configManager.getMessage("prefix") + configManager.getMessage("insufficient-funds"));
            }
            new ClanGUI(clanManager, configManager, player, clan).openLevelUpMenu();
        } else if (slot == 22) {
            new ClanGUI(clanManager, configManager, player, clan).openMainMenu();
        }
    }

    // ─── Участники ────────────────────────────────────────────

    private void handleMembers(Player player, Clan clan, int slot, InventoryClickEvent event) {
        if (slot == 49) { new ClanGUI(clanManager, configManager, player, clan).openMainMenu(); return; }

        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType() != Material.PLAYER_HEAD) return;
        if (!(item.getItemMeta() instanceof SkullMeta skull)) return;

        OfflinePlayer targetPlayer = skull.getOwningPlayer();
        if (targetPlayer == null || targetPlayer.getUniqueId().equals(player.getUniqueId())) return;

        ClanMember self = clan.getMember(player.getUniqueId());
        if (self == null || !self.getRole().hasAccess(Role.CO_LEADER)) return;

        ClanMember target = clan.getMember(targetPlayer.getUniqueId());
        if (target == null || target.getRole().getPriority() >= self.getRole().getPriority()) return;

        if (event.isShiftClick() && event.isRightClick()) {
            clanManager.kickMember(clan, target.getUuid());
            Player tp = Bukkit.getPlayer(target.getUuid());
            if (tp != null) clanManager.removeBuffEffects(tp);
            send(player, configManager.getMessage("prefix")
                    + configManager.getMessage("kicked-player").replace("{player}", target.getName()));
        } else if (event.getClick() == ClickType.MIDDLE && clan.isLeader(player.getUniqueId())) {
            transferLeadership(player, clan, target);
        } else if (event.isLeftClick() && !event.isShiftClick()) {
            if (clanManager.promoteMember(clan, target.getUuid())) {
                send(player, configManager.getMessage("prefix")
                        + "<green>Игрок <yellow>" + target.getName() + " <white>повышен до <yellow>" + target.getRole().getDisplayName());
            }
        } else if (event.isRightClick() && !event.isShiftClick()) {
            if (clanManager.demoteMember(clan, target.getUuid())) {
                send(player, configManager.getMessage("prefix")
                        + "<green>Игрок <yellow>" + target.getName() + " <white>понижен до <yellow>" + target.getRole().getDisplayName());
            }
        }

        new ClanGUI(clanManager, configManager, player, clan).openMembersMenu();
    }

    // ─── Флаги ────────────────────────────────────────────────

    private void handleFlags(Player player, Clan clan, int slot) {
        if (slot == 22) { new ClanGUI(clanManager, configManager, player, clan).openMainMenu(); return; }
        if (slot >= 10 && slot <= 16) {
            int idx = slot - 10;
            List<ConfigManager.FlagConfig> flags = configManager.getAvailableFlags();
            if (idx < flags.size()) {
                ClanFlag flag = ClanFlag.fromKey(flags.get(idx).key());
                if (flag != null) {
                    clanManager.toggleFlag(clan, flag);
                    new ClanGUI(clanManager, configManager, player, clan).openFlagsMenu();
                }
            }
        }
    }

    // ─── Депозит ──────────────────────────────────────────────

    private void handleDeposit(Player player, Clan clan, int slot) {
        if (slot == 22) { new ClanGUI(clanManager, configManager, player, clan).openMainMenu(); return; }

        double amount = switch (slot) {
            case 11 -> 100;
            case 12 -> 500;
            case 13 -> 1000;
            case 14 -> 5000;
            case 15 -> 10000;
            default -> -1;
        };

        if (amount <= 0) return;
        if (vaultHook == null) { send(player, configManager.getMessage("prefix") + "<red>Vault не подключён"); return; }
        if (!vaultHook.hasBalance(player, amount)) { send(player, configManager.getMessage("prefix") + configManager.getMessage("insufficient-funds")); return; }

        vaultHook.withdraw(player, amount);
        clanManager.deposit(clan, amount);
        send(player, configManager.getMessage("prefix") + configManager.getMessage("deposit-success")
                .replace("{amount}", String.format("%.2f", amount)));
        new ClanGUI(clanManager, configManager, player, clan).openDepositMenu();
    }

    // ─── Смена лидера ─────────────────────────────────────────

    private void handleTransfer(Player player, Clan clan, int slot, InventoryClickEvent event) {
        if (slot == 49) { new ClanGUI(clanManager, configManager, player, clan).openMainMenu(); return; }
        if (!clan.isLeader(player.getUniqueId())) return;

        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType() != Material.PLAYER_HEAD) return;
        if (!(item.getItemMeta() instanceof SkullMeta skull)) return;

        OfflinePlayer targetPlayer = skull.getOwningPlayer();
        if (targetPlayer == null || targetPlayer.getUniqueId().equals(player.getUniqueId())) return;

        ClanMember target = clan.getMember(targetPlayer.getUniqueId());
        if (target == null || target.getRole() == Role.LEADER) return;

        transferLeadership(player, clan, target);
        player.closeInventory();
    }

    // ─── Алтарь ───────────────────────────────────────────────

    private void handleAltar(Player player, Clan clan, int slot, InventoryClickEvent event) {
        if (slot == 22) { new ClanGUI(clanManager, configManager, player, clan).openMainMenu(); return; }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;

        NamespacedKey bpKey = new NamespacedKey(clanManager.getDatabase().getPlugin(), "blueprint_id");
        String blueprintId = clicked.getItemMeta().getPersistentDataContainer().get(bpKey, PersistentDataType.STRING);

        if (blueprintId != null) {
            AltarManager.BuyResult result = altarManager.buyCore(player, clan, blueprintId);
            switch (result) {
                case OK -> {
                    player.closeInventory();
                    send(player, configManager.getPrefix()
                            + "<green>Вы купили ядро алтаря! ПКМ по земле, чтобы установить.");
                }
                case NO_MONEY -> send(player, configManager.getPrefix()
                        + "<red>Недостаточно средств на балансе клана.");
                case LIMIT_REACHED -> send(player, configManager.getPrefix()
                        + "<red>Лимит алтарей исчерпан или уровень клана мал.");
                case INVENTORY_FULL -> send(player, configManager.getPrefix()
                        + "<red>Освободите место в инвентаре.");
            }
            if (result != AltarManager.BuyResult.OK) {
                new ClanGUI(clanManager, configManager, player, clan).openAltarMenu(altarManager);
            }
            return;
        }

        if (slot == 15) {
            // Показываем недостроенные алтари в чате
            player.closeInventory();
            boolean any = false;
            for (clan.altar.model.AltarInstance a : altarManager.getClanAltarList(clan.getId())) {
                if (!a.isActivated()) {
                    altarManager.sendMissingBlocks(player, a);
                    any = true;
                }
            }
            if (!any) send(player, configManager.getPrefix() + "<gray>Все алтари активированы или алтарей нет.");
        }
    }

    private void transferLeadership(Player player, Clan clan, ClanMember target) {
        ClanMember self = clan.getMember(player.getUniqueId());
        if (self == null || target == null) return;

        target.setRole(Role.LEADER);
        self.setRole(Role.CO_LEADER);
        clan.setLeaderId(target.getUuid());

        // Сохраняем в БД через прямой доступ (временное решение)
        clanManager.getDatabase().updateMemberRole(clan.getId(), target.getUuid(), Role.LEADER);
        clanManager.getDatabase().updateMemberRole(clan.getId(), player.getUniqueId(), Role.CO_LEADER);
        clanManager.getDatabase().updateClan(clan);

        send(player, configManager.getMessage("prefix")
                + "<green>Лидерство передано <yellow>" + target.getName());
    }

    // ─── Хелпер ───────────────────────────────────────────────

    private void send(Player player, String mini) {
        player.sendMessage(mm.deserialize("<italic:false>" + mini));
    }
}
