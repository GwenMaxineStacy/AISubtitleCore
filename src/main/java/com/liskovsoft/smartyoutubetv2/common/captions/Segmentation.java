// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 GwenMaxineStacy
// See LICENSE and the limited section 7 permission in ADDITIONAL-PERMISSIONS.md.

package com.liskovsoft.smartyoutubetv2.common.captions;

import com.liskovsoft.smartyoutubetv2.common.captions.Timeline.Cue;
import java.util.*;
import java.util.regex.*;
import org.json.JSONObject;

final class Segmentation {
    private static final Set<String> BREAKS = new HashSet<>(Arrays.asList((
            "actually also although and anyway as basically because but eventually frankly honestly hopefully however if instead just like literally " +
            "maybe meanwhile nevertheless nonetheless now okay or otherwise perhaps personally probably right since so suddenly then therefore though thus unless until well while").split(" ")));
    private static final Pattern STAMP = Pattern.compile("(\\d+)\\s*-->\\s*(\\d+)");
    private static final Pattern END = Pattern.compile("[,.。?？！!；;…؟۔\\n]$");
    private final boolean characters;
    private final String space;

    Segmentation(String language) {
        boolean joined = language.matches("^(zh|yue|ja|th|lo|km|my).*");
        space = joined ? "" : " ";
        characters = joined || language.startsWith("ko");
    }

    private int size(String text) {
        return characters ? text.length() : text.trim().isEmpty() ? 0 : text.trim().split("\\s+").length;
    }

    static final int PAUSE_MS = 1000;

    private boolean boundary(Cue left, Cue right) {
        return right.start-left.end > PAUSE_MS || (!right.text.isEmpty() && "[(♪".indexOf(right.text.charAt(0)) >= 0);
    }

    private static int groupEnd(List<Cue> input, int start) {
        int end=start+1;
        while (end<input.size() && input.get(end).start-input.get(end-1).end<=PAUSE_MS) end++;
        return end;
    }

    private Cue join(Cue left, Cue right) {
        return new Cue(left.start,right.end,left.text+space+right.text);
    }

    private List<Cue> pass(List<Cue> lines, boolean pauses) {
        List<Cue> result = new ArrayList<>();
        Cue current = null;
        int count = 0;
        int length = 0;
        for (Cue line : lines) {
            String text = line.text.replaceFirst("^>>\\s*","").replace(">>"," ").trim();
            if (text.isEmpty()) continue;
            int combined = length + size(space) + size(text);
            Cue next = new Cue(line.start,line.end,text);
            if (current == null || boundary(current,line) || END.matcher(current.text).find()
                    || combined > (characters ? 30 : 15)
                    || pauses && count > 1 && BREAKS.contains(line.text.toLowerCase(Locale.ROOT).split("\\s+",2)[0])) {
                if (current != null) result.add(current);
                current = next;
                count = 1;
                length = size(text);
            } else {
                current = join(current,next);
                length = combined;
                count++;
            }
        }
        if (current != null) result.add(current);
        return result;
    }

    List<Cue> optimizeResponse(List<Cue> source, List<Cue> response) {
        if (!covers(source,response)) return optimize(source);
        List<Cue> repaired = new ArrayList<>();
        int cursor = 0;
        for (Cue line : response) {
            if (size(line.text) <= (characters ? 30 : 20)) {
                repaired.add(line);
                continue;
            }
            while (cursor < source.size() && source.get(cursor).end <= line.start) cursor++;
            int start = cursor;
            while (cursor < source.size() && source.get(cursor).start < line.end) cursor++;
            List<Cue> original = source.subList(start,cursor);
            if (original.isEmpty() || original.get(0).start < line.start
                    || original.get(original.size()-1).end > line.end
                    || !retainsWords(original,Collections.singletonList(line))) return optimize(source);
            repaired.addAll(original);
        }
        List<Cue> result=optimize(repaired);
        return covers(source,result) ? result : optimize(source);
    }

    List<Cue> optimize(List<Cue> lines) {
        List<Cue> parts = pass(lines,false);
        int oversized = 0;
        for (Cue part : parts) if (part.text.length() > 250) oversized++;
        if (oversized*5 > parts.size()) parts = pass(lines,true);
        List<Cue> output = new ArrayList<>();
        int minimum = characters ? 15 : 11;
        int maximum = characters ? 25 : 20;
        for (int index=0; index<parts.size(); index++) {
            Cue current = parts.get(index);
            while (size(current.text)<minimum && index+1<parts.size()) {
                Cue next = parts.get(index+1);
                if (boundary(current,next) || size(current.text)+size(space)+size(next.text)>maximum) break;
                current = join(current,next);
                index++;
            }
            output.add(current);
        }
        for (int index=output.size()-1; index>0; index--) {
            Cue right = output.get(index);
            Cue left = output.get(index-1);
            if (size(right.text)<minimum && !boundary(left,right)
                    && size(left.text)+size(space)+size(right.text)<=maximum) {
                output.set(index-1,join(left,right));
                output.remove(index);
            }
        }
        return output;
    }

    List<Cue> preview(List<Cue> source) {
        List<Cue> result = new ArrayList<>();
        for (int start=0; start<source.size();) {
            int end=Timeline.boundary(source,start,60000);
            result.addAll(optimize(source.subList(start,end)));
            start=end;
        }
        return result;
    }

    static String encodeGroups(List<Cue> lines) {
        StringBuilder groups=new StringBuilder("[");
        for (int start=0;start<lines.size();) {
            int end=groupEnd(lines,start);
            if (start>0) groups.append(',');
            groups.append(encode(lines.subList(start,end)));
            start=end;
        }
        return groups.append(']').toString();
    }

    static String encode(List<Cue> lines) {
        StringBuilder result = new StringBuilder("[");
        for (Cue line : lines) {
            String text = line.text.replaceAll("\\s+"," ").trim();
            if (text.isEmpty()) continue;
            if (result.length()>1) result.append(',');
            result.append("{\"s\":").append(line.start).append(",\"e\":").append(line.end)
                    .append(",\"t\":").append(JSONObject.quote(text)).append('}');
        }
        return result.append(']').toString();
    }

    static List<Cue> parse(String response) {
        List<Cue> output = new ArrayList<>();
        if (response == null) return output;
        String[] rows = clean(response).split("\\r?\\n");
        for (int index=0; index<rows.length;) {
            Matcher stamp = STAMP.matcher(rows[index++].trim());
            if (!stamp.matches()) continue;
            StringBuilder text = new StringBuilder();
            while (index<rows.length && !rows[index].trim().isEmpty() && !rows[index].contains("-->")) {
                if (text.length()>0) text.append('\n');
                text.append(rows[index++].trim());
            }
            try {
                if (text.length()>0) output.add(new Cue(Long.parseLong(stamp.group(1)),Long.parseLong(stamp.group(2)),text.toString()));
            } catch (NumberFormatException invalid) {
                return Collections.emptyList();
            }
        }
        return output;
    }

    static String clean(String text) {
        return text.replaceAll("(?is)<(think|thinking|reasoning)>.*?</\\1>","").trim()
                .replaceFirst("(?i)^```(?:json|vtt|webvtt|markdown)?\\s*","").replaceFirst("\\s*```$","").trim();
    }

    static boolean covers(List<Cue> input, List<Cue> output) {
        if (input.isEmpty() || output.isEmpty()) return false;
        long first = input.get(0).start, last = first;
        for (Cue line : input) last = Math.max(last,line.end);
        long previous = first;
        for (Cue line : output) {
            if (line.start<previous || line.end>last || line.end-line.start<=1) return false;
            previous = line.end;
        }
        int cursor=0;
        for (int start=0;start<input.size();) {
            int limit=groupEnd(input,start);
            long begin=input.get(start).start, end=input.get(limit-1).end;
            int from=cursor;
            long covered=begin;
            while (cursor<output.size() && output.get(cursor).start<end) {
                Cue span=output.get(cursor++);
                if (span.start<begin || span.end>end || span.start-covered>2000) return false;
                covered=span.end;
            }
            if (cursor==from || end-covered>2000
                    || !retainsWords(input.subList(start,limit),output.subList(from,cursor))) return false;
            start=limit;
        }
        return cursor==output.size();
    }

    static boolean retainsWords(List<Cue> input, List<Cue> output) {
        StringBuilder before = new StringBuilder(), after = new StringBuilder();
        for (Cue line : input) before.append(line.text);
        for (Cue line : output) after.append(line.text);
        return CaptionLines.sameWords(before.toString().replace(">>",""),after.toString().replace(">>",""));
    }

    static void replace(List<Cue> track, List<Cue> chunk, List<Cue> replacement) {
        long start = chunk.get(0).start, end = chunk.get(chunk.size()-1).end;
        Iterator<Cue> iterator = track.iterator();
        while (iterator.hasNext()) {
            Cue item = iterator.next();
            if (item.end>start && item.start<end) iterator.remove();
        }
        track.addAll(replacement);
        Collections.sort(track,(left,right) -> Long.compare(left.start,right.start));
    }
}
