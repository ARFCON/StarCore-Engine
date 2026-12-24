package frfix;

import com.fs.starfarer.api.ModManagerAPI;
import com.fs.starfarer.api.ModSpecAPI;
import com.fs.starfarer.api.SettingsAPI;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public final class CsvFix {
    private CsvFix() {
    }

    public static JSONArray loadCsv(SettingsAPI settings, String path, String modId) {
        try {
            ModManagerAPI manager = settings.getModManager();
            ModSpecAPI spec = manager == null ? null : manager.getModSpec(modId);
            if (spec == null || spec.getPath() == null) {
                return new JSONArray();
            }
            File file = new File(new File(spec.getPath()), path.replace('/', File.separatorChar));
            if (!file.isFile()) {
                return new JSONArray();
            }
            String text = decode(Files.readAllBytes(file.toPath()));
            List<List<String>> rows = parse(text);
            if (rows.isEmpty()) {
                return new JSONArray();
            }
            List<String> header = rows.get(0);
            JSONArray result = new JSONArray();
            for (int i = 1; i < rows.size(); i++) {
                List<String> row = rows.get(i);
                if (row.size() == 1 && row.get(0).trim().isEmpty()) {
                    continue;
                }
                JSONObject entry = new JSONObject();
                for (int j = 0; j < header.size(); j++) {
                    String key = header.get(j).trim();
                    Object value = j < row.size() ? row.get(j) : "";
                    entry.put(key, value);
                }
                result.put(entry);
            }
            return result;
        } catch (Throwable failure) {
            try {
                return settings.loadCSV(path, modId);
            } catch (Throwable fallbackFailure) {
                return new JSONArray();
            }
        }
    }

    private static String decode(byte[] raw) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(raw)).toString();
            if (text.startsWith("\uFEFF")) {
                text = text.substring(1);
            }
            return text;
        } catch (CharacterCodingException failure) {
            return new String(raw, Charset.forName("GBK"));
        }
    }

    private static List<List<String>> parse(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(ch);
                }
            } else if (ch == '"') {
                quoted = true;
            } else if (ch == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (ch == '\n') {
                row.add(field.toString());
                field.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else if (ch != '\r') {
                field.append(ch);
            }
        }
        row.add(field.toString());
        if (row.size() != 1 || !row.get(0).isEmpty()) {
            rows.add(row);
        }
        return rows;
    }
}
