package com.freshfish.mathmaster.dialogue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

/** Immutable, localized dialogue graph. A caller owns the current node and any game effects. */
public record DialogueScript(String title, String start, Map<String, Actor> actors, Map<String, Node> nodes) {
    public static final int CONTINUE = -1;
    private static final int MAX_CHOICES = 4;

    public sealed interface Actor permits Picture, PlayerActor, EntityActor {}

    public record Picture(ResourceLocation texture, int textureWidth, int textureHeight,
                          int u, int v, int width, int height) implements Actor {
        public Picture {
            if (textureWidth < 1 || textureHeight < 1 || textureWidth > 4096 || textureHeight > 4096
                    || width < 1 || height < 1 || u < 0 || v < 0
                    || u > textureWidth - width || v > textureHeight - height) {
                throw new IllegalArgumentException("Dialogue image region is outside " + texture);
            }
        }
    }

    public record PlayerActor() implements Actor {}
    public record EntityActor(ResourceLocation type) implements Actor {}
    public enum Presentation { LINE, TITLE, IMAGE }
    public record Choice(String text, String next) {}

    public record Node(String id, String speaker, String actor, String text, Presentation presentation,
                       int duration, String next, List<Choice> choices) {
        public Node {
            choices = List.copyOf(choices);
        }

        /** An empty target is a normal ending. A missing result is an invalid choice. */
        public Optional<String> target(int choice) {
            if (choices.isEmpty()) return choice == CONTINUE ? Optional.of(next) : Optional.empty();
            return choice >= 0 && choice < choices.size() ? Optional.of(choices.get(choice).next()) : Optional.empty();
        }
    }

    public DialogueScript {
        actors = Map.copyOf(actors);
        nodes = Map.copyOf(nodes);
        requireTarget(nodes, start);
        for (Node node : nodes.values()) {
            requireId(node.id());
            if (!node.actor().isEmpty() && !actors.containsKey(node.actor())) {
                throw new IllegalArgumentException("Unknown dialogue actor " + node.actor());
            }
            if (node.presentation() == Presentation.IMAGE && !(actors.get(node.actor()) instanceof Picture)) {
                throw new IllegalArgumentException("Image cutscene requires a picture actor: " + node.id());
            }
            if (node.duration() < 0 || node.duration() > 200
                    || (node.presentation() == Presentation.LINE && node.duration() != 0)) {
                throw new IllegalArgumentException("Invalid cutscene duration at " + node.id());
            }
            if (node.choices().size() > MAX_CHOICES || (!node.choices().isEmpty()
                    && (node.presentation() != Presentation.LINE || !node.next().isEmpty()))) {
                throw new IllegalArgumentException("Invalid set of choices at " + node.id());
            }
            if (!node.next().isEmpty()) requireTarget(nodes, node.next());
            for (Choice choice : node.choices()) {
                if (!choice.next().isEmpty()) requireTarget(nodes, choice.next());
            }
        }
    }

    public static DialogueScript load(ResourceManager resources, ResourceLocation id) throws IOException {
        ResourceLocation path = id.withPath("dialogue/" + id.getPath() + ".json");
        try (var reader = resources.getResourceOrThrow(path).openAsReader()) {
            return parse(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (RuntimeException exception) {
            throw new IOException("Invalid dialogue script " + id, exception);
        }
    }

    public static DialogueScript parse(JsonObject document) {
        if (GsonHelper.getAsInt(document, "format") != 1) {
            throw new IllegalArgumentException("Unsupported dialogue format");
        }
        var actors = new LinkedHashMap<String, Actor>();
        for (var entry : GsonHelper.getAsJsonObject(document, "actors").entrySet()) {
            requireId(entry.getKey());
            var object = entry.getValue().getAsJsonObject();
            Actor actor = switch (GsonHelper.getAsString(object, "kind")) {
                case "image" -> picture(object);
                case "player" -> new PlayerActor();
                case "entity" -> new EntityActor(ResourceLocation.parse(GsonHelper.getAsString(object, "resource")));
                default -> throw new IllegalArgumentException("Unknown dialogue actor kind: " + entry.getKey());
            };
            actors.put(entry.getKey(), actor);
        }
        var nodes = new LinkedHashMap<String, Node>();
        for (var element : GsonHelper.getAsJsonArray(document, "nodes")) {
            var object = element.getAsJsonObject();
            String id = GsonHelper.getAsString(object, "id");
            var choices = new ArrayList<Choice>();
            if (object.has("choices")) {
                for (var elementChoice : GsonHelper.getAsJsonArray(object, "choices")) {
                    var choice = elementChoice.getAsJsonObject();
                    choices.add(new Choice(requiredText(choice, "text"), GsonHelper.getAsString(choice, "next", "")));
                }
            }
            var node = new Node(id, GsonHelper.getAsString(object, "speaker", ""),
                    GsonHelper.getAsString(object, "actor", ""), requiredText(object, "text"),
                    Presentation.valueOf(GsonHelper.getAsString(object, "presentation", "line").toUpperCase(Locale.ROOT)),
                    GsonHelper.getAsInt(object, "duration", 0), GsonHelper.getAsString(object, "next", ""), choices);
            if (nodes.putIfAbsent(id, node) != null) throw new IllegalArgumentException("Duplicate dialogue node " + id);
        }
        return new DialogueScript(requiredText(document, "title"), GsonHelper.getAsString(document, "start"), actors, nodes);
    }

    private static Picture picture(JsonObject object) {
        int width = GsonHelper.getAsInt(object, "width");
        int height = GsonHelper.getAsInt(object, "height");
        return new Picture(ResourceLocation.parse(GsonHelper.getAsString(object, "resource")), width, height,
                GsonHelper.getAsInt(object, "u", 0), GsonHelper.getAsInt(object, "v", 0),
                GsonHelper.getAsInt(object, "region_width", width), GsonHelper.getAsInt(object, "region_height", height));
    }

    private static String requiredText(JsonObject object, String key) {
        String value = GsonHelper.getAsString(object, key);
        if (value.isBlank()) throw new IllegalArgumentException("Empty dialogue field " + key);
        return value;
    }

    private static void requireId(String id) {
        if (!id.matches("[a-z][a-z0-9_]{0,47}")) throw new IllegalArgumentException("Invalid dialogue ID " + id);
    }

    private static void requireTarget(Map<String, Node> nodes, String target) {
        if (!nodes.containsKey(target)) throw new IllegalArgumentException("Missing dialogue node " + target);
    }
}
