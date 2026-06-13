package clan.altar;

import clan.altar.model.AltarBlueprint;
import clan.altar.model.AltarInstance;
import clan.manager.ClanManager;
import clan.manager.ConfigManager;
import clan.model.Clan;
import clan.model.Role;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Обрабатывает установку ядра алтаря (ПКМ) и удаление (SHIFT+ПКМ по ядру).
 */
public final class AltarBuildListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final AltarManager altarManager;
    private final ClanManager clanManager;
    private final ConfigManager configManager;

    public AltarBuildListener(AltarManager altarManager, ClanManager clanManager, ConfigManager configManager) {
        this.altarManager = altarManager;
        this.clanManager = clanManager;
        this.configManager = configManager;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getClickedBlock() == null) return;

        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();

        // ─── Проверяем, не является ли блок частью любого кланового алтаря ───
        AltarInstance altar = altarManager.findAltarAt(clicked.getLocation());
        if (altar != null) {
            // Отменяем открытие ванильных GUI (маяк, якорь возрождения и т.д.)
            event.setCancelled(true);
            
            // SHIFT+ПКМ — удаление
            if (player.isSneaking()) {
                handleRemoveAltar(player, altar);
                return;
            }
            // Обычный ПКМ по АКТИВИРОВАННОМУ алтарю — спец-возможности
            if (altar.isActivated()) {
                if ("distorter".equals(altar.blueprint().id())) {
                    handleDistorterClick(player, altar);
                    return;
                }
            } else {
                send(player, "<gray>Алтарь ещё не <gradient:#FFD700:#FF55FF>активирован</gradient>. " +
                        "<gray>Постойте рядом с ним 5 секунд, когда он будет полностью собран.");
            }
        }

        // ─── Обычный ПКМ с ядром в руке ────────────────────────────────────────────
        ItemStack inHand = event.getItem();
        if (!altarManager.isCoreItem(inHand)) return;

        // Это наш предмет — отменяем обычное поведение.
        event.setCancelled(true);

        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) {
            send(player, "<red>Вы не состоите в клане.");
            return;
        }

        String blueprintId = altarManager.getBlueprintFromItem(inHand);
        if (blueprintId == null) {
            send(player, "<red>Ошибка: ядро повреждено (не найден чертёж).");
            return;
        }

        AltarBlueprint bp = altarManager.getBlueprint(blueprintId).orElse(null);
        if (bp == null) {
            send(player, "<red>Ошибка: чертёж '" + blueprintId + "' не существует.");
            return;
        }

        // Лимит алтарей
        int limit = altarManager.getAltarLimit(clan.getLevel());
        int current = altarManager.getClanAltarCount(clan.getId());
        if (current >= limit) {
            send(player, "<red>Ваш клан достиг лимита алтарей (" + current + "/" + limit
                    + "). Повысьте уровень клана или удалите старый алтарь (SHIFT+ПКМ по ядру).");
            return;
        }

        Block target = clicked.getRelative(event.getBlockFace());
        if (!target.getType().isAir() && !target.isReplaceable()) {
            send(player, "<red>Здесь нельзя поставить ядро — место занято.");
            return;
        }

        target.setType(bp.coreMaterial());
        if (altarManager.placeCore(player, clan, target, bp) == null) {
            send(player, "<red>Не удалось установить ядро алтаря.");
            return;
        }

        consumeOne(player, event);
        send(player, "<gradient:#FF55FF:#5555FF>Ядро установлено (" + bp.displayName() + ")</gradient> "
                + "<gray>Стройте по подсветке партиклами.");
    }


    // ─── Удаление алтаря Shift+ПКМ ──────────────────────────────────────────────

    private void handleRemoveAltar(Player player, AltarInstance altar) {
        altarManager.removeAltar(altar);

        // Координаты и мир для сообщения
        org.bukkit.Location core = altar.core();
        String coords = "(" + core.getBlockX() + ", " + core.getBlockY() + ", " + core.getBlockZ()
                + " в мире " + core.getWorld().getName() + ")";
        send(player, "<gradient:#FFD700:#FF5555>Алтарь убран</gradient> <gray>" + coords);
    }

    private void handleDistorterClick(Player player, AltarInstance altar) {
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null || clan.getId() != altar.clanId()) {
            send(player, "<red>Это не алтарь вашего клана.");
            return;
        }

        // Призывать могут только лидеры/замы
        if (!clan.hasRoleOrHigher(player.getUniqueId(), Role.CO_LEADER)) {
            send(player, "<red>Только лидер или заместитель может активировать призыв к оружию.");
            return;
        }

        altarManager.triggerCallToArms(player, altar);
    }

    // ─── Хелперы ────────────────────────────────────────────────────────────────

    private void consumeOne(Player player, PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (item == null) return;
        int amount = item.getAmount();
        if (amount <= 1) {
            player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        } else {
            item.setAmount(amount - 1);
        }
    }

    private void send(Player player, String mini) {
        player.sendMessage(mm.deserialize("<italic:false>" + configManager.getPrefix() + mini));
    }
}
