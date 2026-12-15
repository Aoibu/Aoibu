package net.aoibu.core.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Animated coloured text: every call with a higher frame number gives the next picture.
 * Clients that only know the 16 old colours (Bedrock, old Java) show the nearest colour.
 */
public final class Anim {
    private Anim() {}

    public enum Type {
        /** One colour. */
        STATIC,
        /** The whole text fades from one colour to the next. */
        PULSE,
        /** The colours flow through the letters. */
        WAVE,
        /** Every colour of the rainbow flows through the letters. */
        RAINBOW,
        /** A bright light sweeps over the text now and then. */
        SHINE,
        /** The text switches between the colours (no fading). */
        FLASH;

        public static Type parse(String s) {
            try {
                return valueOf(s.trim().toUpperCase(Locale.ROOT));
            } catch (Exception e) {
                return STATIC;
            }
        }
    }

    public static TextColor color(String hexOrName) {
        if (hexOrName == null) return TextColor.color(0xFFFFFF);
        String s = hexOrName.trim();
        if (s.startsWith("#")) {
            TextColor c = TextColor.fromHexString(s);
            return c == null ? TextColor.color(0xFFFFFF) : c;
        }
        var named = net.kyori.adventure.text.format.NamedTextColor.NAMES.value(s.toLowerCase(Locale.ROOT));
        return named == null ? TextColor.color(0xFFFFFF) : named;
    }

    public static List<TextColor> colors(List<String> list) {
        List<TextColor> out = new ArrayList<>();
        for (String s : list) out.add(color(s));
        if (out.isEmpty()) out.add(TextColor.color(0xFFFFFF));
        return out;
    }

    public static TextColor lerp(TextColor a, TextColor b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(a.red() + (b.red() - a.red()) * t);
        int g = (int) Math.round(a.green() + (b.green() - a.green()) * t);
        int bl = (int) Math.round(a.blue() + (b.blue() - a.blue()) * t);
        return TextColor.color(r, g, bl);
    }

    /** A point on a looping gradient through all colours, pos in [0, 1). */
    public static TextColor cyclic(List<TextColor> colors, double pos) {
        int n = colors.size();
        if (n == 1) return colors.get(0);
        pos = pos - Math.floor(pos);
        double scaled = pos * n;
        int i = (int) Math.floor(scaled) % n;
        return lerp(colors.get(i), colors.get((i + 1) % n), scaled - Math.floor(scaled));
    }

    public static TextColor hsv(double hue, double sat, double val) {
        java.awt.Color c = java.awt.Color.getHSBColor((float) (hue - Math.floor(hue)), (float) sat, (float) val);
        return TextColor.color(c.getRed(), c.getGreen(), c.getBlue());
    }

    /** The text as it looks at this frame. A frame is one step of the animation (10 per second). */
    public static Component render(String text, List<TextColor> colors, Type type, long frame, boolean bold) {
        if (text == null || text.isEmpty()) return Component.empty();
        TextComponent.Builder b = Component.text();
        int len = text.length();
        switch (type) {
            case STATIC -> b.append(Component.text(text, colors.get(0)));
            case PULSE -> b.append(Component.text(text, cyclic(colors, frame / 30.0)));
            case FLASH -> b.append(Component.text(text, colors.get((int) ((frame / 6) % colors.size()))));
            case WAVE -> {
                for (int i = 0; i < len; i++)
                    b.append(Component.text(text.charAt(i), cyclic(colors, i / 10.0 - frame / 20.0)));
            }
            case RAINBOW -> {
                for (int i = 0; i < len; i++)
                    b.append(Component.text(text.charAt(i), hsv(i / 14.0 - frame / 40.0, 0.85, 1)));
            }
            case SHINE -> {
                TextColor base = colors.get(0);
                TextColor light = colors.size() > 1 ? colors.get(1) : TextColor.color(0xFFFFFF);
                int cycle = len + 22;
                int pos = (int) (frame % cycle) - 3;
                for (int i = 0; i < len; i++) {
                    int d = Math.abs(i - pos);
                    TextColor c = d == 0 ? light : d == 1 ? lerp(base, light, 0.55) : base;
                    b.append(Component.text(text.charAt(i), c));
                }
            }
        }
        Component out = b.build();
        return bold ? out.decorate(TextDecoration.BOLD) : out;
    }
}
