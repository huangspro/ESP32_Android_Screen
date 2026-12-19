package com.hhy.esp32;

import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class CommandHandler {

    private static final int MAX_BUFFER_SIZE = 4096;

    private static final Set<String> COMMANDS = new HashSet<>(Arrays.asList(
            "CREATE", "UPDATE", "DELETE", "CLEAR", "VISIBLE",
            "SET_TEXT", "SET_COLOR", "SET_SIZE", "SET_PROGRESS",
            "GET_TEXT", "GET_PROGRESS"));

    private static final Set<String> TYPES = new HashSet<>(Arrays.asList(
            "BUTTON", "TEXT", "INPUT", "MULTI_INPUT",
            "PROGRESS", "LINE", "CIRCLE", "RECT"));

    private static final Pattern NUMBER = Pattern.compile("-?\\d+");

    private final UI ui;
    private final Handler handler;
    private final Map<String, String> controls = new HashMap<>();
    private final StringBuilder buf = new StringBuilder();

    public CommandHandler(UI ui) {
        this.ui = ui;
        this.handler = new Handler(Looper.getMainLooper());
    }

    public synchronized void feed(String data) {
        if (data == null || data.isEmpty()) return;

        for (int i = 0; i < data.length(); i++) {
            char c = data.charAt(i);

            if (c == '\r' || c == '\n') {
                // 换行是强制边界：先把已到达的完整命令解析掉
                parseStream();
                continue;
            }

            if (buf.length() >= MAX_BUFFER_SIZE) buf.setLength(0);
            buf.append(c);
        }

        parseStream();
    }

    private void parseStream() {
        while (buf.length() > 0) {
            int start = findCommandStart();
            if (start < 0) {
                retainPossibleCommandPrefix();
                return;
            }
            if (start > 0) buf.delete(0, start);

            ParseResult r = tryParseCommand();
            if (r == null) return;

            if (!r.valid) {
                int next = findNextCommandStart(1);
                if (next >= 0) buf.delete(0, next);
                else buf.setLength(0);
                continue;
            }

            String command = r.command;
            buf.delete(0, r.length);
            execute(command);
        }
    }

    private static class ParseResult {
        final boolean valid;
        final String command;
        final int length;
        ParseResult(boolean valid, String command, int length) {
            this.valid = valid;
            this.command = command;
            this.length = length;
        }
    }

    private ParseResult tryParseCommand() {
        int count = 0;
        int[] commas = new int[10];
        for (int i = 0; i < buf.length(); i++) {
            if (buf.charAt(i) != ',') continue;

            if (count >= 9 && isCommandStartAt(i + 1)) break;

            commas[count++] = i;

            if (count == 9) {
                String header = buf.substring(0, commas[0]);
                if (!COMMANDS.contains(header))
                    return new ParseResult(false, null, 0);

                int end = findCommandEnd();
                if (end == -2) return null;
                if (end < 0) return new ParseResult(false, null, 0);

                return validateCommand(buf.substring(0, end), end);
            }
        }
        return null;
    }

    private int findCommandEnd() {
        int pos = 0, field = 0;
        String[] values = new String[10];
        while (pos < buf.length()) {
            int comma = buf.indexOf(",", pos);
            if (comma < 0) return -2;
            values[field++] = buf.substring(pos, comma);
            pos = comma + 1;
            if (field == 9) return findP2End(pos, values);
        }
        return -2;
    }

    private int findP2End(int start, String[] fields) {
        String type = fields[2];
        int pos = start;
        while (pos <= buf.length()) {
            int comma = buf.indexOf(",", pos);
            if (comma < 0) {
                String remaining = buf.substring(start);
                if (isValidP2(type, remaining)) return buf.length();
                return -2;
            }
            String p2 = buf.substring(start, comma);
            if (isValidP2(type, p2)) {
                return isCommandStartAt(comma + 1) ? comma : -2;
            }
            pos = comma + 1;
        }
        return -2;
    }

    private boolean isValidP2(String type, String p2) {
        if ("*".equals(p2)) return true;
        if ("TEXT".equals(type)) return NUMBER.matcher(p2).matches();
        if ("BUTTON".equals(type) || "INPUT".equals(type) || "MULTI_INPUT".equals(type))
            return false;
        if ("PROGRESS".equals(type) || "LINE".equals(type)
                || "CIRCLE".equals(type) || "RECT".equals(type))
            return isColor(p2);
        return false;
    }

    private ParseResult validateCommand(String command, int length) {
        String[] p = command.split(",", -1);
        if (p.length != 10) return new ParseResult(false, null, length);
        if (!COMMANDS.contains(p[0])) return new ParseResult(false, null, length);

        if (p[1].isEmpty() || "*".equals(p[1])) {
            if (!"CLEAR".equals(p[0])) return new ParseResult(false, null, length);
        }

        if ("CREATE".equals(p[0]) || "UPDATE".equals(p[0])) {
            if (!TYPES.contains(p[2])) return new ParseResult(false, null, length);
            for (int i = 4; i <= 7; i++)
                if (!isNumber(p[i])) return new ParseResult(false, null, length);
        }

        return new ParseResult(true, command, length);
    }

    private int findCommandStart() {
        for (int i = 0; i < buf.length(); i++)
            if (isCommandStartAt(i)) return i;
        return -1;
    }

    private int findNextCommandStart(int from) {
        for (int i = from; i < buf.length(); i++)
            if (isCommandStartAt(i)) return i;
        return -1;
    }

    private boolean isCommandStartAt(int pos) {
        for (String cmd : COMMANDS) {
            String prefix = cmd + ",";
            if (pos + prefix.length() <= buf.length()
                    && buf.substring(pos, pos + prefix.length()).equals(prefix))
                return true;
        }
        return false;
    }

    private void retainPossibleCommandPrefix() {
        int max = 0;
        for (String cmd : COMMANDS) {
            String prefix = cmd + ",";
            for (int i = 1; i < prefix.length(); i++) {
                if (buf.length() >= i
                        && buf.substring(buf.length() - i).equals(prefix.substring(0, i)))
                    max = Math.max(max, i);
            }
        }
        String tail = max > 0 ? buf.substring(buf.length() - max) : "";
        buf.setLength(0);
        buf.append(tail);
    }

    private boolean isNumber(String v) {
        return NUMBER.matcher(v).matches();
    }

    private boolean isColor(String v) {
        return v.matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?");
    }

    public void execute(String command) {
        try {
            String[] p = command.trim().split(",", -1);
            if (p.length != 10) return;

            String cmd = p[0].trim();
            String id = p[1].trim();
            String type = p[2].trim();
            String text = decode(p[3]);
            int x = toInt(p[4]);
            int y = toInt(p[5]);
            int w = toInt(p[6]);
            int h = toInt(p[7]);
            String p1 = p[8].trim();
            String p2 = p[9].trim();

            handler.post(() -> {
                try {
                    dispatch(cmd, id, type, text, x, y, w, h, p1, p2);
                } catch (Exception ignored) {
                }
            });
        } catch (Exception ignored) {
        }
    }

    private void dispatch(String cmd, String id, String type, String text,
                          int x, int y, int w, int h, String p1, String p2) {
        switch (cmd) {
            case "CREATE":
                create(id, type, text, x, y, w, h, p1, p2);
                break;
            case "UPDATE":
                checkId(id);
                ui.remove(id);
                controls.remove(id);
                create(id, type, text, x, y, w, h, p1, p2);
                break;
            case "DELETE":
                checkId(id);
                ui.remove(id);
                controls.remove(id);
                break;
            case "CLEAR":
                ui.clear();
                controls.clear();
                break;
            case "VISIBLE":
                checkId(id);
                if (ui.getView(id) == null)
                    throw new IllegalArgumentException();
                ui.visible(id, Boolean.parseBoolean(p1));
                break;
            case "SET_TEXT":
                checkId(id);
                ui.setText(id, text);
                break;
            case "SET_COLOR":
                checkType(id, "TEXT");
                ui.color(id, p1);
                break;
            case "SET_SIZE":
                checkType(id, "TEXT");
                ui.textSize(id, Integer.parseInt(p1));
                break;
            case "SET_PROGRESS":
                checkType(id, "PROGRESS");
                ui.setProgress(id, Integer.parseInt(p1));
                break;
            case "GET_TEXT":
                checkId(id);
                ui.getText(id);
                break;
            case "GET_PROGRESS":
                checkType(id, "PROGRESS");
                ui.getProgress(id);
                break;
            default:
                throw new IllegalArgumentException();
        }
    }

    private void create(String id, String type, String text,
                        int x, int y, int w, int h, String p1, String p2) {
        if (controls.containsKey(id)) throw new IllegalArgumentException();
        switch (type) {
            case "BUTTON":
                ui.button(id, x, y, w, h, text, p1);
                break;
            case "TEXT":
                ui.text(id, x, y, w, h, text, Integer.parseInt(p2), p1);
                break;
            case "INPUT":
                ui.input(id, x, y, w, h, text, p1);
                break;
            case "MULTI_INPUT":
                ui.multiInput(id, x, y, w, h, text, p1);
                break;
            case "PROGRESS":
                ui.progress(id, x, y, w, h, Integer.parseInt(p1), p2);
                break;
            case "LINE":
                ui.line(id, x, y, w, h, Integer.parseInt(p1), p2);
                break;
            case "CIRCLE":
                ui.circle(id, x, y, w, h, Integer.parseInt(p1), p2);
                break;
            case "RECT":
                ui.rect(id, x, y, w, h, Integer.parseInt(p1), p2);
                break;
            default:
                throw new IllegalArgumentException();
        }
        controls.put(id, type);
    }

    private void checkId(String id) {
        if (!controls.containsKey(id)) throw new IllegalArgumentException();
    }

    private void checkType(String id, String type) {
        checkId(id);
        if (!type.equals(controls.get(id))) throw new IllegalArgumentException();
    }

    private int toInt(String v) {
        return "*".equals(v) ? 0 : Integer.parseInt(v);
    }

    private String decode(String v) {
        if ("*".equals(v)) return "";
        try {
            return URLDecoder.decode(v, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return v;
        }
    }
}