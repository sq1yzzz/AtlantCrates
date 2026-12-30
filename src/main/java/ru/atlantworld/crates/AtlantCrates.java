package ru.atlantworld.crates;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.*;

public class AtlantCrates extends JavaPlugin implements Listener, CommandExecutor {

    private final MiniMessage mm = MiniMessage.miniMessage();
    private Location crateLoc;
    private TextDisplay holo;
    private boolean busy = false;

    private static String tag(String s) {
        return s.replace('{', '<').replace('}', '>');
    }

    private final String TITLE = tag("{gradient:#9D4EDD:#FF4D8D}{bold}✦ Древняя Сокровищница ✦{/bold}{/gradient}");
    private final String PREFIX = tag("{gradient:#9D4EDD:#FF4D8D}{bold}[ᴀɴᴛʟᴀɴᴛ ᴡᴏʀʟᴅ]{/bold}{/gradient} ");

    private record ItemEntry(String name, Material mat, double chance, String command, String perm) {}

    private final List<ItemEntry> ranks = List.of(
        new ItemEntry(tag("{gradient:#E0AAFF:#C77DFF}{bold}⚓ SAILOR{/bold}{/gradient}"), Material.HEART_OF_THE_SEA, 45, "lp user %p% parent set sailor", "group.sailor"),
        new ItemEntry(tag("{gradient:#C77DFF:#9D4EDD}{bold}⚔ CORSAIR{/bold}{/gradient}"), Material.TRIDENT, 28, "lp user %p% parent set corsair", "group.corsair"),
        new ItemEntry(tag("{gradient:#FF8FA3:#FF4D8D}{bold}🧭 QUARTERMASTER{/bold}{/gradient}"), Material.RECOVERY_COMPASS, 15, "lp user %p% parent set quartermaster", "group.quartermaster"),
        new ItemEntry(tag("{gradient:#FF4D8D:#9D4EDD}{bold}👑 CAPTAIN{/bold}{/gradient}"), Material.ENCHANTED_GOLDEN_APPLE, 9, "lp user %p% parent set captain", "group.captain"),
        new ItemEntry(tag("{gradient:#9D4EDD:#FF4D8D}{bold}🐉 LEVIATHAN{/bold}{/gradient}"), Material.DRAGON_EGG, 3, "lp user %p% parent set leviathan", "group.leviathan")
    );

    private final List<ItemEntry> bonusRewards = List.of(
        new ItemEntry(tag("{gradient:#FFD166:#F77F00}{bold}🪙 100 ᴍᴄ Coins{/bold}{/gradient}"), Material.GOLD_NUGGET, 40, "points give %p% 100", ""),
        new ItemEntry(tag("{gradient:#FFD166:#F77F00}{bold}💰 250 ᴍᴄ Coins{/bold}{/gradient}"), Material.GOLD_INGOT, 25, "points give %p% 250", ""),
        new ItemEntry(tag("{gradient:#FFD166:#F77F00}{bold}👑 500 ᴍᴄ Coins{/bold}{/gradient}"), Material.GOLD_BLOCK, 15, "points give %p% 500", ""),
        new ItemEntry(tag("{gradient:#00F5D4:#00BBF9}{bold}💎 50 Атлантов{/bold}{/gradient}"), Material.PRISMARINE_CRYSTALS, 15, "eco give %p% 50", ""),
        new ItemEntry(tag("{gradient:#00F5D4:#00BBF9}{bold}🔱 150 Атлантов{/bold}{/gradient}"), Material.DIAMOND, 5, "eco give %p% 150", "")
    );

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("acrate")).setExecutor(this);
        if (getConfig().contains("loc")) {
            crateLoc = getConfig().getLocation("loc");
            spawnHolo();
        }
    }

    @Override
    public void onDisable() {
        if (holo != null) holo.remove();
    }

    private void spawnHolo() {
        if (crateLoc == null || crateLoc.getWorld() == null) return;
        if (holo != null) holo.remove();
        crateLoc.getWorld().getNearbyEntities(crateLoc.clone().add(0.5, 2, 0.5), 2, 3, 2).forEach(e -> {
            if (e instanceof TextDisplay) e.remove();
        });
        holo = crateLoc.getWorld().spawn(crateLoc.clone().add(0.5, 1.95, 0.5), TextDisplay.class, td -> {
            td.setBillboard(Display.Billboard.CENTER);
            td.setBackgroundColor(Color.fromARGB(160, 20, 8, 35));
            td.text(mm.deserialize(tag(
                "{gradient:#9D4EDD:#FF4D8D}{bold}✦ ДОНАТ-АЛТАРЬ ✦{/bold}{/gradient}\n" +
                "{white}Выбей до {gradient:#9D4EDD:#FF4D8D}{bold}LEVIATHAN{/bold}{/gradient}\n" +
                "{color:#E0AAFF}ЛКМ — обзор{/color} {dark_gray}|{/dark_gray} {color:#FF8FA3}ПКМ — открыть{/color}"
            )));
        });
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] args) {
        if (!s.hasPermission("atlantcrates.admin")) return true;
        if (args.length == 1 && args[0].equalsIgnoreCase("set") && s instanceof Player p) {
            var b = p.getTargetBlockExact(5);
            if (b == null) {
                p.sendMessage(mm.deserialize(tag("{red}Наведите прицел вплотную на блок алтаря!")));
                return true;
            }
            crateLoc = b.getLocation();
            getConfig().set("loc", crateLoc);
            saveConfig();
            spawnHolo();
            p.sendMessage(mm.deserialize(PREFIX + tag("{white}Алтарь установлен!")));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            String path = "keys." + args[1].toLowerCase();
            int add = Integer.parseInt(args[2]);
            getConfig().set(path, getConfig().getInt(path) + add);
            saveConfig();
            s.sendMessage(mm.deserialize(tag("{green}Выдано +" + add + " ключей для " + args[1])));
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target != null) {
                target.sendMessage(mm.deserialize(PREFIX + tag("{white}Получено {color:#FF8FA3}{bold}+" + add + " Печать Атлантиды{/bold}{/color}!")));
            }
        }
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (crateLoc == null || e.getClickedBlock() == null || !e.getClickedBlock().getLocation().equals(crateLoc)) return;
        e.setCancelled(true);
        if (e.getAction() == Action.LEFT_CLICK_BLOCK) openMenu(e.getPlayer());
        else if (e.getAction() == Action.RIGHT_CLICK_BLOCK) startOpen(e.getPlayer());
    }

    private void openMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, mm.deserialize(TITLE));
        ItemStack g1 = glass(Material.PURPLE_STAINED_GLASS_PANE);
        ItemStack g2 = glass(Material.MAGENTA_STAINED_GLASS_PANE);
        for (int i = 0; i < 27; i++) inv.setItem(i, i % 2 == 0 ? g1 : g2);

        for (int i = 0; i < ranks.size(); i++) {
            ItemEntry pr = ranks.get(i);
            ItemStack it = new ItemStack(pr.mat());
            ItemMeta m = it.getItemMeta();
            m.displayName(mm.deserialize(pr.name()));
            m.lore(List.of(
                Component.empty(),
                mm.deserialize(tag("{gray}▸ Шанс: {color:#E0AAFF}{bold}" + pr.chance() + "%{/bold}{/color}")),
                mm.deserialize(tag("{gray}▸ Если ранг уже есть: {color:#FFD166}Бонус-кейс с валютой!{/color}"))
            ));
            it.setItemMeta(m);
            inv.setItem(11 + i, it);
        }

        int keys = getConfig().getInt("keys." + p.getName().toLowerCase());
        ItemStack btn = new ItemStack(Material.ECHO_SHARD);
        ItemMeta bm = btn.getItemMeta();
        bm.displayName(mm.deserialize(tag("{gradient:#9D4EDD:#FF4D8D}{bold}✦ ПРОБУДИТЬ АЛТАРЬ ✦{/bold}{/gradient}")));
        bm.lore(List.of(
            mm.deserialize(tag("{white}Ключей: {color:#FF8FA3}{bold}" + keys + " шт.{/bold}{/color}")),
            mm.deserialize(tag("{color:#C77DFF}▶ Нажми, чтобы запустить 3D-ритуал{/color}"))
        ));
        btn.setItemMeta(bm);
        inv.setItem(22, btn);
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!e.getView().title().equals(mm.deserialize(TITLE))) return;
        e.setCancelled(true);
        if (e.getRawSlot() == 22 && e.getWhoClicked() instanceof Player p) {
            p.closeInventory();
            startOpen(p);
        }
    }
    private void startOpen(Player p) {
        if (busy) {
            p.sendMessage(mm.deserialize(tag("{color:#FF8FA3}Алтарь уже занят!")));
            return;
        }
        String path = "keys." + p.getName().toLowerCase();
        int keys = getConfig().getInt(path);
        if (keys <= 0) {
            p.sendMessage(mm.deserialize(PREFIX + tag("{white}Нет ключей! Сайт: {color:#9D4EDD}antlant.millida.trade{/color}")));
            return;
        }
        getConfig().set(path, keys - 1);
        saveConfig();
        busy = true;
        if (holo != null) holo.remove();

        Bukkit.broadcast(mm.deserialize(PREFIX + tag("{white}Игрок {color:#E0AAFF}{bold}" + p.getName() + "{/bold}{/color} открывает {gradient:#9D4EDD:#FF4D8D}{bold}Сокровищницу{/bold}{/gradient}!")));
        crateLoc.getWorld().playSound(crateLoc, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.2f);

        ItemEntry winRank = roll(ranks);
        run3DOrbit(p, ranks, winRank, false);
    }

    private ItemEntry roll(List<ItemEntry> list) {
        double r = Math.random() * 100, sum = 0;
        for (ItemEntry pr : list) {
            if (r <= (sum += pr.chance())) return pr;
        }
        return list.get(0);
    }

    private void run3DOrbit(Player p, List<ItemEntry> pool, ItemEntry winner, boolean isBonus) {
        Location c = crateLoc.clone().add(0.5, 1.85, 0.5);
        World w = c.getWorld();

        List<ItemDisplay> items = new ArrayList<>();
        List<TextDisplay> labels = new ArrayList<>();
        for (ItemEntry pr : pool) {
            items.add(w.spawn(c, ItemDisplay.class, e -> {
                e.setItemStack(new ItemStack(pr.mat()));
                e.setBillboard(Display.Billboard.CENTER);
                e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.85f), new AxisAngle4f()));
            }));
            labels.add(w.spawn(c, TextDisplay.class, e -> {
                e.setBillboard(Display.Billboard.CENTER);
                e.setBackgroundColor(Color.fromARGB(130, 20, 10, 35));
                e.text(mm.deserialize(pr.name()));
            }));
        }

        int winIdx = pool.indexOf(winner);
        var d1 = isBonus ? new Particle.DustOptions(Color.fromRGB(255, 209, 102), 1.2f) : new Particle.DustOptions(Color.fromRGB(157, 78, 221), 1.2f);
        var d2 = isBonus ? new Particle.DustOptions(Color.fromRGB(0, 245, 212), 1.2f) : new Particle.DustOptions(Color.fromRGB(255, 77, 141), 1.2f);

        new BukkitRunnable() {
            int t = 0;
            double ang = 0;
            double spd = 0.25;

            @Override
            public void run() {
                if (t < 95) {
                    if (t > 55) spd = Math.max(0.03, spd * 0.96);
                    ang += spd;
                    double rad = t < 15 ? 1.3 * (t / 15.0) : 1.3;
                    for (int i = 0; i < pool.size(); i++) {
                        double a = ang + i * (Math.PI * 2 / pool.size());
                        Location l = c.clone().add(Math.cos(a) * rad, Math.sin(t * 0.15 + i) * 0.1, Math.sin(a) * rad);
                        items.get(i).teleport(l);
                        labels.get(i).teleport(l.clone().add(0, 0.65, 0));
                    }
                    w.spawnParticle(Particle.END_ROD, c, 1, 0.1, 0.4, 0.1, 0.01);
                    if (t % 6 == 0) {
                        w.playSound(c, isBonus ? Sound.ENTITY_EXPERIENCE_ORB_PICKUP : Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.85f + t * 0.008f);
                    }
                    t++;
                    return;
                }
                if (t == 95) {
                    for (int i = 0; i < pool.size(); i++) {
                        if (i != winIdx) {
                            items.get(i).remove();
                            labels.get(i).remove();
                        }
                    }
                    items.get(winIdx).teleport(c);
                    items.get(winIdx).setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(1.35f), new AxisAngle4f()));
                    labels.get(winIdx).teleport(c.clone().add(0, 0.9, 0));
                    w.playSound(c, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f, 1.1f);
                }
                for (double i = -0.8; i <= 0.8; i += 0.25) {
                    w.spawnParticle(Particle.DUST, c.clone().add(i, 0.8, 0), 1, d1);
                    w.spawnParticle(Particle.DUST, c.clone().add(i, -0.8, 0), 1, d2);
                    w.spawnParticle(Particle.DUST, c.clone().add(0.8, i, 0), 1, d2);
                    w.spawnParticle(Particle.DUST, c.clone().add(-0.8, i, 0), 1, d1);
                }
                if (t++ >= 135) {
                    items.get(winIdx).remove();
                    labels.get(winIdx).remove();
                    finishStage(p, winner, winIdx, isBonus);
                    cancel();
                }
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    private void finishStage(Player p, ItemEntry win, int idx, boolean isBonus) {
        if (isBonus) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), win.command().replace("%p%", p.getName()));
            p.sendMessage(mm.deserialize(PREFIX + tag("{white}Бонусная награда: ") + win.name() + tag("{white}!")));
            p.showTitle(Title.title(mm.deserialize(win.name()), mm.deserialize(tag("{white}Компенсация зачислена!")), Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(400))));
            busy = false;
            spawnHolo();
            return;
        }

        boolean hasHigher = false;
        for (int i = idx; i < ranks.size(); i++) {
            if (p.hasPermission(ranks.get(i).perm())) {
                hasHigher = true;
                break;
            }
        }

        if (!hasHigher) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), win.command().replace("%p%", p.getName()));
            p.showTitle(Title.title(mm.deserialize(win.name()), mm.deserialize(tag("{white}Привилегия успешно получена!")), Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(400))));
            busy = false;
            spawnHolo();
        } else {
            p.sendMessage(mm.deserialize(PREFIX + tag("{white}У вас уже есть этот ранг или круче! {color:#FFD166}Запускаем бонусный кейс с валютой...")));
            p.playSound(p.getLocation(), Sound.BLOCK_PORTAL_TRIGGER, 0.8f, 1.4f);
            ItemEntry winBonus = roll(bonusRewards);
            run3DOrbit(p, bonusRewards, winBonus, true);
        }
    }

    private ItemStack glass(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.empty());
        it.setItemMeta(meta);
        return it;
    }
}
