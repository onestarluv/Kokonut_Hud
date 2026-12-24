package kr.toxicity.hud.api.manager;

import kr.toxicity.hud.api.BetterHudAPI;
import lombok.Getter;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Supplier;

/**
 * Shader manager
 */
public interface ShaderManager {
    /**
     * Defines constant (#Define)
     * @param key name
     * @param value value
     */
    void addConstant(@NotNull String key, @NotNull String value);

    /**
     * Adds shader tag to some shader file.
     * Default: #GenerateOtherMainMethod with an empty list in all files.
     * @param type type of shader
     * @param supplier tag function
     */
    void addTagSupplier(@NotNull ShaderType type, @NotNull ShaderManager.ShaderTagSupplier supplier);

    /**
     * Empty tag.
     */
    ShaderTag EMPTY_TAG = newTag()
            .add("GenerateOtherMainMethod", Collections.emptyList())
            .add("GenerateOtherDefinedMethod", Collections.emptyList());
    /**
     * Empty tag supplier.
     */
    ShaderTagSupplier EMPTY_SUPPLIER = () -> EMPTY_TAG;


    /**
     * A supplier of shader tag.
     */
    @FunctionalInterface
    interface ShaderTagSupplier extends Supplier<ShaderTag> {
        /**
         * Pluses supplier with others.
         * @param other another supplier
         * @return new supplier
         */
        default ShaderTagSupplier plus(@NotNull ShaderManager.ShaderTagSupplier other) {
            return () -> get().plus(other.get());
        }
    }

    /**
     * Creates new shader tag
     * @return new tag
     */
    static @NotNull ShaderTag newTag() {
        return new ShaderTag();
    }

    /**
     * Shader tag.
     */
    class ShaderTag {
        private final Map<String, List<String>> lines = new HashMap<>();

        /**
         * Private initializer.
         */
        private ShaderTag() {
        }

        /**
         * Adds to tag
         * newTag()
         *  .add("GenerateOtherMainMethod", Collections.emptyList())
         *  .add("OtherYouWant", someList);
         * @param tag tag name
         * @param line tag list
         * @return self
         */
        public @NotNull ShaderTag add(@NotNull String tag, @NotNull List<String> line) {
            Objects.requireNonNull(tag);
            Objects.requireNonNull(line);
            var get = lines.get(tag);
            if (get == null) lines.put(tag, line);
            else {
                var list = new ArrayList<String>(get.size() + line.size());
                list.addAll(get);
                list.addAll(line);
                lines.put(tag, list);
            }
            return this;
        }

        /**
         * Sums two different tags to new one.
         * @param tag another tag
         * @return new merged tag
         */
        public @NotNull ShaderTag plus(@NotNull ShaderTag tag) {
            Objects.requireNonNull(tag);
            var newTag = new ShaderTag();
            lines.forEach(newTag::add);
            tag.lines.forEach(newTag::add);
            return newTag;
        }

        /**
         * Gets a list from name
         * @param tagName name
         * @return tag list or null
         */
        @ApiStatus.Internal
        @Nullable
        public List<String> get(@NotNull String tagName) {
            return lines.get(tagName);
        }
    }

    /**
     * Represents BetterHud's shader files.
     */
    @Getter
    enum ShaderType {
        /**
         * text vsh
         */
        TEXT_VERTEX("vsh"),
        /**
         * text fsh
         */
        TEXT_FRAGMENT("fsh")

        ;
        private final @NotNull String extension;


        ShaderType(@NotNull String extension) {
            this.extension = extension;
        }

        /**
         * Reads all lines of the shader file bundled in the plugin jar.
         * The shader has to match the code that writes the glyph colours, so copies that older versions left in the data
         * folder (shaders/) are not used.
         * @return all line.
         */
        public @NotNull List<String> lines(@NotNull String overlay) {
            var path = "shaders/" + overlay + "/text." + extension;
            try (
                    var stream = Objects.requireNonNull(BetterHudAPI.inst().bootstrap().resource(path), "Unknown resource: " + path);
                    var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
            ) {
                return reader.lines().toList();
            } catch (IOException e) {
                throw new UncheckedIOException("Unable to read " + path, e);
            }
        }
    }
}
