package caldoris.arsenal.util;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class Chat {
    private Chat() {
    }

    private static final int KEEP = 4000;
    private static final ArrayDeque<String> SENT = new ArrayDeque<>();
    private static final ArrayDeque<Object> SENT_IDS = new ArrayDeque<>();

    public static MutableComponent white(String s) {
        return Component.literal(s).withStyle(ChatFormatting.WHITE);
    }

    public static MutableComponent gray(String s) {
        return Component.literal(s).withStyle(ChatFormatting.GRAY);
    }

    public static MutableComponent aqua(String s) {
        return Component.literal(s).withStyle(ChatFormatting.DARK_AQUA);
    }

    public static MutableComponent purple(String s) {
        return Component.literal(s).withStyle(ChatFormatting.DARK_PURPLE);
    }

    public static volatile ChatComponent captured;

    public static ChatComponent chat() {
        if (captured != null) return captured;
        try {
            ChatComponent direct = Minecraft.getInstance().gui.hud.getChat();
            if (direct != null) return direct;
        } catch (Throwable ignored) {
        }
        try {
            ChatComponent deep = find(Minecraft.getInstance().gui, 0);
            if (deep != null) return deep;
        } catch (Throwable ignored) {
        }
        try {
            Object gui = Minecraft.getInstance().gui;
            if (gui == null) return null;
            for (Class<?> c = gui.getClass(); c != null; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (ChatComponent.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        return (ChatComponent) f.get(gui);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[Arsenal] couldn't reach chat: " + e);
        }
        return null;
    }

    private static ChatComponent find(Object o, int depth) throws IllegalAccessException {
        if (o == null || depth > 2) return null;
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
                if (!ChatComponent.class.isAssignableFrom(f.getType())
                        && !f.getType().getName().startsWith("net.minecraft.client.gui")) continue;
                f.setAccessible(true);
                Object v = f.get(o);
                if (v instanceof ChatComponent cc) return cc;
                ChatComponent r = find(v, depth + 1);
                if (r != null) return r;
            }
        }
        return null;
    }

    public static void addToChat(ChatComponent chat, Component message) {
        try {
            for (java.lang.reflect.Method m : ChatComponent.class.getMethods()) {
                if (m.getName().equals("addClientSystemMessage") && m.getParameterCount() == 1 && m.getParameterTypes()[0] == Component.class) {
                    m.invoke(chat, message);
                    return;
                }
            }
            for (java.lang.reflect.Method m : ChatComponent.class.getMethods()) {
                if (!m.getName().equals("addMessage") || m.getParameterCount() != 4) continue;
                Class<?>[] t = m.getParameterTypes();
                if (t[0] != Component.class) continue;
                Object source = null;
                for (Field f : t[2].getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && t[2].isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        Object v = f.get(null);
                        if (v != null && f.getName().toUpperCase().contains("CLIENT")) { source = v; break; }
                        if (source == null) source = v;
                    }
                }
                m.invoke(chat, message, null, source, null);
                return;
            }
            for (java.lang.reflect.Method m : ChatComponent.class.getMethods()) {
                if (m.getName().equals("addMessage") && m.getParameterCount() == 1) {
                    m.invoke(chat, message);
                    return;
                }
            }
        } catch (Exception e) {
            System.err.println("[Arsenal] couldn't add chat message: " + e);
        }
    }

    private static void remember(Component c) {
        synchronized (SENT) {
            SENT.addLast(c.getString());
            SENT_IDS.add(c);
            while (SENT_IDS.size() > KEEP) SENT_IDS.removeFirst();
            while (SENT.size() > KEEP) SENT.removeFirst();
        }
    }

    public static void send(FabricClientCommandSource source, Component message) {
        remember(message);
        ChatComponent chat = chat();
        Set<Object> before = snapshot(chat);
        source.sendFeedback(message);
        markNew(chat, before);
    }

    private static Set<Object> snapshot(ChatComponent chat) {
        Set<Object> out = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        if (chat == null) return out;
        for (Field f : ChatComponent.class.getDeclaredFields()) {
            try {
                if (!java.util.Collection.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                Object v = f.get(chat);
                if (v instanceof java.util.Collection<?> c) {
                    for (Object o : new java.util.ArrayList<Object>(c)) if (o instanceof GuiMessage) out.add(o);
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private static void markNew(ChatComponent chat, Set<Object> before) {
        if (chat == null) return;
        Set<Object> now = snapshot(chat);
        synchronized (SENT) {
            for (Object o : now) if (!before.contains(o)) MY_MESSAGES.add(o);
        }
    }

    private static final Set<Object> MY_MESSAGES = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    public static void sendLines(FabricClientCommandSource source, List<Component> lines) {
        MutableComponent all = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) all.append(Component.literal("\n"));
            all.append(lines.get(i));
        }
        send(source, all);
    }

    public static void send(Component message) {
        remember(message);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            ChatComponent chat = chat();
            if (chat != null) {
                Set<Object> before = snapshot(chat);
                addToChat(chat, message);
                markNew(chat, before);
            }
        });
    }

    public static void error(FabricClientCommandSource source, String text) {
        send(source, white(text));
    }

    public static void deleteAllFromChat() {
        Set<String> ours;
        java.util.Set<Object> ids;
        java.util.Set<Object> mine;
        synchronized (SENT) {
            ours = new HashSet<>(SENT);
            SENT.clear();
            ids = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            ids.addAll(SENT_IDS);
            SENT_IDS.clear();
            mine = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            mine.addAll(MY_MESSAGES);
            MY_MESSAGES.clear();
        }
        Minecraft.getInstance().execute(() -> {
            ChatComponent chat = chat();
            if (chat == null) {
                System.err.println("[Arsenal] stop: couldn't find the chat component");
                return;
            }
            int[] removed = {0};
            walk(chat, ours, ids, mine, removed, 0, java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()));
            System.err.println("[Arsenal] stop: removed " + removed[0] + " chat entries (" + ours.size() + " texts, " + mine.size() + " tracked)");
            refresh(chat);
        });
    }

    private static void walk(Object o, Set<String> ours, Set<Object> ids, Set<Object> mine, int[] removed, int depth, Set<Object> seen) {
        if (o == null || depth > 4 || !seen.add(o)) return;
        try {
            if (o instanceof java.util.Collection<?> c) {
                try {
                    int before = c.size();
                    boolean has = false;
                    for (Object e : c) if (e instanceof GuiMessage || e instanceof GuiMessage.Line) { has = true; break; }
                    if (has) System.err.println("[Arsenal] stop: chat list " + c.getClass().getName() + " with " + before + " entries");
                    Set<Object> extra = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                    if (c instanceof List<?> list) {
                        for (int i = 0; i < list.size(); i++) {
                            if (!isArsenalError(textOf(list.get(i)))) continue;
                            for (int j : new int[]{i - 1, i + 1}) {
                                if (j >= 0 && j < list.size() && String.valueOf(textOf(list.get(j))).startsWith("Unknown or incomplete command")) extra.add(list.get(j));
                            }
                        }
                    }
                    c.removeIf(e -> extra.contains(e) || isOurs(e, ours, ids, mine));
                    removed[0] += before - c.size();
                } catch (UnsupportedOperationException ignored) {
                }
                for (Object e : new java.util.ArrayList<Object>(c)) walk(e, ours, ids, mine, removed, depth + 1, seen);
                return;
            }
            if (o instanceof java.util.Map<?, ?> m) {
                for (Object e : new java.util.ArrayList<Object>(m.values())) walk(e, ours, ids, mine, removed, depth + 1, seen);
                return;
            }
            Class<?> k = o.getClass();
            if (k.isArray() || k.isPrimitive() || k.getName().startsWith("java.")) return;
            if (!k.getName().startsWith("net.minecraft.") && !k.getName().startsWith("com.mojang.")) return;
            if (o instanceof GuiMessage || o instanceof GuiMessage.Line) return;
            for (Class<?> c = k; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
                    try {
                        f.setAccessible(true);
                        walk(f.get(o), ours, ids, mine, removed, depth + 1, seen);
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable t) {
            System.err.println("[Arsenal] chat walk: " + t);
        }
    }

    private static void refresh(ChatComponent chat) {
        for (String name : new String[]{"refreshTrimmedMessages", "rescaleChat", "refresh"}) {
            for (java.lang.reflect.Method m : ChatComponent.class.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != 0) continue;
                try {
                    m.setAccessible(true);
                    m.invoke(chat);
                    return;
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static final java.util.regex.Pattern COMMAND_ERROR = java.util.regex.Pattern.compile("(^|[\\s/:])arsenal[\\s<]");

    private static boolean isArsenalError(String s) {
        if (s == null) return false;
        if (s.contains("<--[HERE]") && COMMAND_ERROR.matcher(s).find()) return true;
        return false;
    }

    private static String textOf(Object o) {
        try {
            if (o instanceof GuiMessage m) return m.content().getString();
            if (o instanceof GuiMessage.Line l) return l.parent().content().getString();
        } catch (Exception ignored) {
        }
        return null;
    }

    private static boolean isOurs(Object o, Set<String> ours, Set<Object> ids, Set<Object> mine) {
        try {
            Component c = null;
            if (o instanceof GuiMessage m) {
                if (mine.contains(m)) return true;
                c = m.content();
            } else if (o instanceof GuiMessage.Line l) {
                if (mine.contains(l.parent())) return true;
                c = l.parent().content();
            }
            if (c == null) return false;
            return ids.contains(c) || isArsenalError(c.getString());
        } catch (Exception ignored) {
        }
        return false;
    }
}
