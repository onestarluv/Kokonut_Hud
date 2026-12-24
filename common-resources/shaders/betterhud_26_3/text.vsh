#version 330
#extension GL_ARB_separate_shader_objects : require

#CreateConstant

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#include <minecraft:sample_lightmap.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 3) in ivec2 UV2;
#endif

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
uniform sampler2D Sampler0;
uniform sampler2D Sampler2;
layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
#endif

layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;

layout(location = 4) out float applyColor;

#ifdef IS_GUI
layout(location = 5) out float unfoldX;
layout(location = 6) flat out vec4 unfoldClip;
#endif

bool range(float t, float m1, float m2) {
    return t >= m1 && t <= m2;
}

bool range(vec2 t, vec2 m1, vec2 m2) {
    return range(t.x, m1.x, m2.x) && range(t.y, m1.y, m2.y);
}

bool range(vec3 t, vec3 m1, vec3 m2) {
    return range(t.x, m1.x, m2.x) && range(t.y, m1.y, m2.y) && range(t.z, m1.z, m2.z);
}

#GenerateOtherDefinedMethod

void main() {
    vec3 pos = Position;
    vec2 ui = ceil(2 / vec2(ProjMat[0][0], -ProjMat[1][1]));
    vec2 uiScreen = ui / ScreenSize;
    vec3 color = Color.xyz;
    applyColor = 0;
    vertexColor = Color;
#ifdef IS_GUI
    unfoldX = 0.0;
    unfoldClip = vec4(-1.0e6, 1.0e6, 1.0, 1.0);
#endif
    if (pos.y >= ui.y && ProjMat[3].x == -1) {
        int bit = int(pos.y) >> HEIGHT_BIT;

        if (((bit >> MAX_BIT) & 1) == 1) {

            int id = bit - (1 << MAX_BIT);

            pos.x -= 0.5 * ui.x;
            pos.y -= (bit << HEIGHT_BIT) + ADD_OFFSET + DEFAULT_OFFSET;

            float xGui = 0;
            float yGui = 0;
            float layer = 0;
            float opacity = 1;
            int property = 0;

            switch (id) {
                #CreateLayout
            }

            vertexColor *= vec4(1, 1, 1, opacity);

            //Wave
            if ((property & 1) > 0) {
                pos.y += 4 * sin((GameTime * 1200 + pos.x / ui.x) * 3.1415 * 2);
            }
            //Rainbow
            if ((property & 2) > 0) {
                int hash = int(pos.x) * int(pos.y);
                float time = GameTime * 1200;
                hash = 31 * (hash + int(vertexColor.x + time));
                float r = float(hash % 224 + 32) / 255;
                hash = 31 * (hash + int(vertexColor.y + time));
                float g = float(hash % 224 + 32) / 255;
                hash = 31 * (hash + int(vertexColor.z + time));
                float b = float(hash % 224 + 32) / 255;
                float maxValue = max(max(r, g), b);
                vertexColor = vec4(pow(r / maxValue, 3), pow(g / maxValue, 3), pow(b / maxValue, 3), vertexColor.w);
            }
            //Tiny rainbow
            if ((property & 4) > 0) {
                int hash = int(pos.x) * int(pos.y);
                float time = GameTime * 1200;
                hash = 31 * (hash + int(vertexColor.x + time));
                float r = vertexColor.x + float(hash % 64) / 255;
                hash = 31 * (hash + int(vertexColor.y + time));
                float g = vertexColor.y + float(hash % 64) / 255;
                hash = 31 * (hash + int(vertexColor.z + time));
                float b = vertexColor.z + float(hash % 64) / 255;
                vertexColor = vec4(r, g, b, vertexColor.w);
            }

            //Unfold: the colour is a code written by bootstrap Unfold.kt, x is measured from the point the panel opens from
#ifdef IS_GUI
            if ((property & 8) > 0) {
                ivec3 code = ivec3(round(Color.rgb * 255.0));
                int start = (code.r << 2) | (code.g >> 6);
                bool closing = (code.g & 32) != 0;
                int tint = (code.g >> 3) & 3;
                int kind = code.b >> 6;
                float reach = float(((code.g & 7) << 6) | (code.b & 63));
                float progress = 1.0;
                if (start < 1000) {
                    float elapsed = mod(GameTime * 24000.0 - float(start), 1000.0);
                    if (elapsed > 900.0) elapsed = 0.0;
                    progress = clamp(elapsed / (closing ? 6.0 : 8.0), 0.0, 1.0);
                }
                float shown = closing ? 1.0 - progress * progress : 1.0 - pow(1.0 - progress, 3.0);
                float visible = 1.0;
                if (kind == 1) visible = closing ? 1.0 - smoothstep(0.7, 1.0, progress) : smoothstep(0.0, 0.15, progress);
                if (kind == 2) visible = closing ? 1.0 - smoothstep(0.0, 0.5, progress) : smoothstep(0.4, 0.9, progress);
                float soft = kind == 3 ? 0.01 : 24.0;
                unfoldX = pos.x;
                if (kind == 1) pos.x -= sign(pos.x) * reach * (1.0 - shown);
                else if (shown < 1.0) unfoldClip = vec4(2.0 - reach * shown, (reach + soft) * shown, soft, 1.0);
                unfoldClip.w = visible;
                vec3 paint = vec3(255.0);
                if (kind != 3 && tint == 1) paint = vec3(143.0, 211.0, 255.0);
                if (kind != 3 && tint == 2) paint = vec3(245.0, 154.0, 35.0);
                if (kind != 3 && tint == 3) paint = vec3(255.0, 143.0, 134.0);
                if (Color.a < 0.998) paint = vec3(10.0, 17.0, 24.0);
                vertexColor = vec4(paint / 255.0, opacity);
            }
#endif

            pos.x += xGui;
            pos.y += yGui;
            pos.z += layer;

        }
    } else {
//HideExp        vec3 exp = vec3(128.0, 255.0, 32.0);
//HideExp        if (ProjMat[3].x == -1 && range(pos.y, ui.y - 60, ui.y - 20) && range(pos.x, ui.x / 2 - 60, ui.x / 2 + 60) && (range(color, exp / 256, exp / 254) || color == vec3(0))) {
//HideExp            vertexColor = vec4(0);
//HideExp        }
    }
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
    vertexColor *= sample_lightmap(Sampler2, UV2);
    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
#endif

    #GenerateOtherMainMethod

    texCoord0 = UV0;
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
}
