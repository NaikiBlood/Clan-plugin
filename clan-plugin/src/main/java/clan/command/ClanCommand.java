package clan.command;

import clan.altar.AltarManager;
import clan.gui.ClanGUI;
import clan.integration.VaultHook;
import clan.manager.ClanManager;
import clan.manager.ConfigManager;
import clan.model.Clan;
import clan.model.ClanMember;
import clan.model.Role;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Collectors;

public class ClanCommand implements CommandExecutor, TabCompleter {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final ClanManager clanManager;
    private final ConfigManager configManager;
    private final VaultHook vaultHook;
    private final AltarManager altarManager;

    private static final List<String> SUB_COMMANDS = List.of(
            "create", "invite", "join", "kick", "leave",
            "deposit", "menu", "chat", "promote", "demote", "admin"
    );

    private static final List<String> ADMIN_SUB_COMMANDS = List.of(
            "delete", "setlevel", "setxp", "reload", "info"
    );

    public ClanCommand(ClanManager clanManager, ConfigManager configManager, VaultHook vaultHook, AltarManager altarManager) {
        this.clanManager = clanManager;
        this.configManager = configManager;
        this.vaultHook = vaultHook;
        this.altarManager = altarManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Только для игроков");
            return true;
        }

        if (args.length == 0) {
            Clan clan = clanManager.getPlayerClan(player.getUniqueId());
            if (clan != null) {
                new ClanGUI(clanManager, configManager, player, clan).openMainMenu();
            } else {
                sendUsage(player);
            }
            return true;
        }

        String sub = args[0].toLowerCase();

        return switch (sub) {
            case "create" -> handleCreate(player, args);
            case "invite" -> handleInvite(player, args);
            case "join" -> handleJoin(player, args);
            case "kick" -> handleKick(player, args);
            case "leave" -> handleLeave(player);
            case "deposit" -> handleDeposit(player, args);
            case "menu" -> handleMenu(player);
            case "chat" -> handleChat(player, args);
            case "promote" -> handlePromote(player, args);
            case "demote" -> handleDemote(player, args);
            case "admin" -> handleAdmin(player, args);
            case "accept-call" -> handleAcceptCall(player);
            default -> { sendUsage(player); yield true; }
        };
    }

    // ─── Подкоманды ───────────────────────────────────────────

    private static final java.util.regex.Pattern SAFE_NAME = java.util.regex.Pattern.compile("^[\\p{L}\\p{N}_ -]{1,32}$");
    private static final java.util.regex.Pattern SAFE_TAG = java.util.regex.Pattern.compile("^[\\p{L}\\p{N}_]{1,8}$");

    private boolean handleCreate(Player player, String[] args) {
        if (args.length < 3) {
            send(player, msg("prefix") + "<red>Использование: /clan create <название> <тег>");
            return true;
        }
        if (!player.hasPermission("clan.create")) {
            send(player, msg("prefix") + msg("no-permission"));
            return true;
        }
        if (clanManager.isInClan(player.getUniqueId())) {
            send(player, msg("prefix") + msg("already-in-clan"));
            return true;
        }
        String name = args[1];
        String tag = args[2];
        if (!SAFE_NAME.matcher(name).matches()) {
            send(player, msg("prefix") + "<red>Название может содержать только буквы, цифры, пробелы, дефисы и _ (макс. 32)");
            return true;
        }
        if (!SAFE_TAG.matcher(tag).matches()) {
            send(player, msg("prefix") + "<red>Тег может содержать только буквы, цифры и _ (макс. 8)");
            return true;
        }
        double cost = configManager.getCreateCost();
        if (cost > 0 && vaultHook != null) {
            if (!vaultHook.hasBalance(player, cost)) {
                send(player, msg("prefix") + msg("insufficient-funds"));
                return true;
            }
            vaultHook.withdraw(player, cost);
        }
        Clan clan = clanManager.createClan(name, tag, player);
        if (clan == null) {
            send(player, msg("prefix") + "<red>Клан с таким названием уже существует");
            return true;
        }
        send(player, msg("prefix") + msg("clan-created").replace("{name}", name));
        return true;
    }

    private boolean handleInvite(Player player, String[] args) {
        if (args.length < 2) {
            send(player, msg("prefix") + "<red>Использование: /clan invite <игрок>");
            return true;
        }
        if (!player.hasPermission("clan.invite")) {
            send(player, msg("prefix") + msg("no-permission"));
            return true;
        }
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) { send(player, msg("prefix") + msg("not-in-clan")); return true; }
        ClanMember member = clan.getMember(player.getUniqueId());
        if (member == null || !member.getRole().hasAccess(Role.CO_LEADER)) {
            send(player, msg("prefix") + msg("no-permission"));
            return true;
        }
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) { send(player, msg("prefix") + "<red>Игрок не найден"); return true; }
        if (clanManager.isInClan(target.getUniqueId())) {
            send(player, msg("prefix") + "<red>Игрок уже в клане");
            return true;
        }
        clanManager.invitePlayer(clan, player.getUniqueId(), target.getUniqueId());
        send(player, msg("prefix") + msg("invited-player").replace("{player}", target.getName()));
        send(target, msg("prefix") + "<green>Вас пригласили в клан <gold>" + clan.getName()
                + "</gold>. Используйте /clan join " + clan.getName());
        return true;
    }

    private boolean handleJoin(Player player, String[] args) {
        if (args.length < 2) {
            send(player, msg("prefix") + "<red>Использование: /clan join <название>");
            return true;
        }
        if (clanManager.isInClan(player.getUniqueId())) {
            send(player, msg("prefix") + msg("already-in-clan"));
            return true;
        }
        Clan targetClan = clanManager.acceptInvite(player.getUniqueId());
        if (targetClan == null || !targetClan.getName().equalsIgnoreCase(args[1])) {
            send(player, msg("prefix") + "<red>У вас нет приглашения в этот клан");
            return true;
        }
        if (clanManager.joinClan(targetClan, player)) {
            send(player, msg("prefix") + msg("joined-clan").replace("{name}", targetClan.getName()));
            clanManager.sendClanChatMessage(targetClan, player,
                    "<yellow>[+] <gray>Игрок <yellow>" + player.getName() + " <gray>присоединился к клану!");
        } else {
            send(player, msg("prefix") + "<red>Клан переполнен");
        }
        return true;
    }

    private boolean handleKick(Player player, String[] args) {
        if (args.length < 2) {
            send(player, msg("prefix") + "<red>Использование: /clan kick <игрок>");
            return true;
        }
        if (!player.hasPermission("clan.kick")) {
            send(player, msg("prefix") + msg("no-permission"));
            return true;
        }
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) { send(player, msg("prefix") + msg("not-in-clan")); return true; }
        ClanMember member = clan.getMember(player.getUniqueId());
        if (member == null || !member.getRole().hasAccess(Role.CO_LEADER)) {
            send(player, msg("prefix") + msg("no-permission"));
            return true;
        }
        Player target = Bukkit.getPlayer(args[1]);
        UUID targetUuid = target != null ? target.getUniqueId() : null;
        if (targetUuid == null) {
            for (ClanMember m : clan.getMembers().values()) {
                if (m.getName().equalsIgnoreCase(args[1])) { targetUuid = m.getUuid(); break; }
            }
        }
        if (targetUuid == null || !clan.hasMember(targetUuid)) {
            send(player, msg("prefix") + "<red>Игрок не найден в клане");
            return true;
        }
        ClanMember targetMember = clan.getMember(targetUuid);
        if (targetMember.getRole() == Role.LEADER) {
            send(player, msg("prefix") + "<red>Нельзя кикнуть лидера");
            return true;
        }
        if (targetMember.getRole().getPriority() >= member.getRole().getPriority()) {
            send(player, msg("prefix") + msg("no-permission"));
            return true;
        }
        clanManager.kickMember(clan, targetUuid);
        send(player, msg("prefix") + msg("kicked-player").replace("{player}", targetMember.getName()));
        if (target != null) {
            send(target, msg("prefix") + "<red>Вас кикнули из клана <yellow>" + clan.getName());
            clanManager.removeBuffEffects(target);
        }
        clanManager.sendClanChatMessage(clan, player,
                "<red>[-] <gray>Игрок <red>" + targetMember.getName() + " <gray>исключён из клана");
        return true;
    }

    private boolean handleLeave(Player player) {
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) { send(player, msg("prefix") + msg("not-in-clan")); return true; }
        if (clan.isLeader(player.getUniqueId())) {
            send(player, msg("prefix") + "<red>Лидер не может покинуть клан. Передайте лидерство или удалите клан");
            return true;
        }
        clanManager.leaveClan(clan, player.getUniqueId());
        clanManager.removeBuffEffects(player);
        send(player, msg("prefix") + msg("left-clan"));
        clanManager.sendClanChatMessage(clan, player,
                "<red>[-] <gray>Игрок <red>" + player.getName() + " <gray>покинул клан");
        return true;
    }

    private boolean handleDeposit(Player player, String[] args) {
        if (!player.hasPermission("clan.deposit")) {
            send(player, msg("prefix") + msg("no-permission"));
            return true;
        }
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) { send(player, msg("prefix") + msg("not-in-clan")); return true; }
        if (args.length < 2) {
            send(player, msg("prefix") + "<gold>Использование: /clan deposit <сумма>");
            return true;
        }
        double amount;
        try { amount = Double.parseDouble(args[1]); }
        catch (NumberFormatException e) { send(player, msg("prefix") + "<red>Введите число"); return true; }
        if (amount <= 0) { send(player, msg("prefix") + "<red>Сумма должна быть положительной"); return true; }
        if (vaultHook == null) { send(player, msg("prefix") + "<red>Vault не подключён"); return true; }
        if (!vaultHook.hasBalance(player, amount)) { send(player, msg("prefix") + msg("insufficient-funds")); return true; }
        vaultHook.withdraw(player, amount);
        clanManager.deposit(clan, amount);
        send(player, msg("prefix") + msg("deposit-success").replace("{amount}", String.format("%.2f", amount)));
        return true;
    }

    private boolean handleMenu(Player player) {
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) { send(player, msg("prefix") + msg("not-in-clan")); return true; }
        new ClanGUI(clanManager, configManager, player, clan).openMainMenu();
        return true;
    }

    private boolean handleChat(Player player, String[] args) {
        if (!player.hasPermission("clan.chat")) {
            send(player, msg("prefix") + msg("no-permission"));
            return true;
        }
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) { send(player, msg("prefix") + msg("not-in-clan")); return true; }
        if (args.length < 2) { send(player, msg("prefix") + "<red>Использование: /clan chat <сообщение>"); return true; }
        String message = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        clanManager.sendClanChatMessage(clan, player, mm.stripTags(message));
        return true;
    }

    private boolean handlePromote(Player player, String[] args) {
        if (args.length < 2) { send(player, msg("prefix") + "<red>Использование: /clan promote <игрок>"); return true; }
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) { send(player, msg("prefix") + msg("not-in-clan")); return true; }
        ClanMember self = clan.getMember(player.getUniqueId());
        if (self == null || !self.getRole().hasAccess(Role.CO_LEADER)) { send(player, msg("prefix") + msg("no-permission")); return true; }
        ClanMember target = findMemberByName(clan, args[1]);
        if (target == null) { send(player, msg("prefix") + "<red>Игрок не найден в клане"); return true; }
        if (target.getRole().getPriority() >= self.getRole().getPriority()) { send(player, msg("prefix") + msg("no-permission")); return true; }
        if (clanManager.promoteMember(clan, target.getUuid())) {
            send(player, msg("prefix") + "<green>Игрок <yellow>" + target.getName()
                    + " <white>повышен до <yellow>" + target.getRole().getDisplayName());
        } else {
            send(player, msg("prefix") + "<red>Нельзя повысить дальше");
        }
        return true;
    }

    private boolean handleDemote(Player player, String[] args) {
        if (args.length < 2) { send(player, msg("prefix") + "<red>Использование: /clan demote <игрок>"); return true; }
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) { send(player, msg("prefix") + msg("not-in-clan")); return true; }
        ClanMember self = clan.getMember(player.getUniqueId());
        if (self == null || !self.getRole().hasAccess(Role.CO_LEADER)) { send(player, msg("prefix") + msg("no-permission")); return true; }
        ClanMember target = findMemberByName(clan, args[1]);
        if (target == null) { send(player, msg("prefix") + "<red>Игрок не найден в клане"); return true; }
        if (target.getRole().getPriority() >= self.getRole().getPriority()) { send(player, msg("prefix") + msg("no-permission")); return true; }
        if (clanManager.demoteMember(clan, target.getUuid())) {
            send(player, msg("prefix") + "<green>Игрок <yellow>" + target.getName()
                    + " <white>понижен до <yellow>" + target.getRole().getDisplayName());
        } else {
            send(player, msg("prefix") + "<red>Нельзя понизить дальше");
        }
        return true;
    }

    private boolean handleAdmin(Player player, String[] args) {
        if (!player.hasPermission("clan.admin")) { send(player, msg("prefix") + msg("no-permission")); return true; }
        if (args.length < 2) { send(player, msg("prefix") + "<red>/clan admin <delete|setlevel|setxp|reload|info>"); return true; }
        return switch (args[1].toLowerCase()) {
            case "delete" -> adminDelete(player, args);
            case "setlevel" -> adminSetLevel(player, args);
            case "setxp" -> adminSetXp(player, args);
            case "reload" -> adminReload(player);
            case "info" -> adminInfo(player, args);
            default -> { send(player, msg("prefix") + "<red>Неизвестная админ-команда"); yield true; }
        };
    }

    // ─── Админ-команды ────────────────────────────────────────

    private boolean adminDelete(Player player, String[] args) {
        if (args.length < 3) { send(player, msg("prefix") + "<red>/clan admin delete <название>"); return true; }
        Clan clan = clanManager.getClanByName(args[2]);
        if (clan == null) { send(player, msg("prefix") + msg("clan-not-found")); return true; }
        String name = clan.getName();
        clanManager.deleteClan(clan);
        send(player, msg("prefix") + msg("clan-deleted").replace("{name}", name));
        return true;
    }

    private boolean adminSetLevel(Player player, String[] args) {
        if (args.length < 4) { send(player, msg("prefix") + "<red>/clan admin setlevel <название> <уровень>"); return true; }
        Clan clan = clanManager.getClanByName(args[2]);
        if (clan == null) { send(player, msg("prefix") + msg("clan-not-found")); return true; }
        try {
            int level = Integer.parseInt(args[3]);
            clanManager.setLevel(clan, level);
            send(player, msg("prefix") + "<green>Клану <yellow>" + clan.getName()
                    + " <white>установлен уровень <yellow>" + level);
        } catch (NumberFormatException e) { send(player, msg("prefix") + "<red>Введите число"); }
        return true;
    }

    private boolean adminSetXp(Player player, String[] args) {
        if (args.length < 4) { send(player, msg("prefix") + "<red>/clan admin setxp <название> <количество>"); return true; }
        Clan clan = clanManager.getClanByName(args[2]);
        if (clan == null) { send(player, msg("prefix") + msg("clan-not-found")); return true; }
        try {
            int xp = Integer.parseInt(args[3]);
            clanManager.setXp(clan, xp);
            send(player, msg("prefix") + "<green>Клану <yellow>" + clan.getName()
                    + " <white>установлено XP: <yellow>" + xp);
        } catch (NumberFormatException e) { send(player, msg("prefix") + "<red>Введите число"); }
        return true;
    }

    private boolean adminReload(Player player) {
        configManager.reload();
        clanManager.loadAllClans();
        send(player, msg("prefix") + "<green>Конфигурация перезагружена");
        return true;
    }

    private boolean adminInfo(Player player, String[] args) {
        Clan clan = args.length >= 3 ? clanManager.getClanByName(args[2]) : clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) { send(player, msg("prefix") + msg("clan-not-found")); return true; }
        send(player, "<gold>═══ Информация о клане ═══");
        send(player, "<gray>Название: <yellow>" + clan.getName());
        send(player, "<gray>Тег: <yellow>" + clan.getTag());
        send(player, "<gray>Лидер: <yellow>" + Bukkit.getOfflinePlayer(clan.getLeaderId()).getName());
        send(player, "<gray>Уровень: <yellow>" + clan.getLevel());
        send(player, "<gray>XP: <yellow>" + clan.getXp());
        send(player, "<gray>Баланс: <yellow>" + String.format("%.2f", clan.getBalance()));
        send(player, "<gray>Участники: <yellow>" + clan.getMembers().size());
        return true;
    }

    // ─── Таб-комплит ──────────────────────────────────────────

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player player)) return List.of();
        if (args.length == 1) {
            return SUB_COMMANDS.stream().filter(s -> s.startsWith(args[0].toLowerCase())).collect(Collectors.toList());
        }
        if (args.length == 2) {
            return switch (args[0].toLowerCase()) {
                case "invite", "kick" -> Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName).filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
                case "join" -> clanManager.getAllClans().stream()
                        .map(Clan::getName).filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
                case "admin" -> ADMIN_SUB_COMMANDS.stream()
                        .filter(s -> s.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
                case "promote", "demote" -> {
                    Clan clan = clanManager.getPlayerClan(player.getUniqueId());
                    if (clan == null) yield List.of();
                    yield clan.getMembers().values().stream()
                            .map(ClanMember::getName).filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                            .collect(Collectors.toList());
                }
                default -> List.of();
            };
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("admin")
                && List.of("delete", "setlevel", "setxp", "info").contains(args[1].toLowerCase())) {
            return clanManager.getAllClans().stream()
                    .map(Clan::getName).filter(n -> n.toLowerCase().startsWith(args[2].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return List.of();
    }

    // ─── Хелперы ──────────────────────────────────────────────

    private void send(Player player, String miniMessage) {
        player.sendMessage(mm.deserialize("<italic:false>" + miniMessage));
    }

    private void sendUsage(Player player) {
        send(player, "<gold>╔═══ Команды клана ═══");
        send(player, "<gold>║ <yellow>/clan create <название> <тег>");
        send(player, "<gold>║ <yellow>/clan invite <игрок>");
        send(player, "<gold>║ <yellow>/clan join <название>");
        send(player, "<gold>║ <yellow>/clan kick <игрок>");
        send(player, "<gold>║ <yellow>/clan leave");
        send(player, "<gold>║ <yellow>/clan deposit <сумма>");
        send(player, "<gold>║ <yellow>/clan menu");
        send(player, "<gold>║ <yellow>/clan promote <игрок>");
        send(player, "<gold>║ <yellow>/clan demote <игрок>");
        send(player, "<gold>║ <yellow>/clan chat <сообщение>");
        send(player, "<gold>╚════════════════════════");
    }

    private ClanMember findMemberByName(Clan clan, String name) {
        return clan.getMembers().values().stream()
                .filter(m -> m.getName().equalsIgnoreCase(name))
                .findFirst().orElse(null);
    }

    private boolean handleAcceptCall(Player player) {
        altarManager.acceptCallToArms(player);
        return true;
    }

    private String msg(String key) {
        return configManager.getMessage(key);
    }
}
