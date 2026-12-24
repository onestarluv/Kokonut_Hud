package kr.toxicity.hud.shader

import kr.toxicity.hud.api.yaml.YamlArray

enum class ShaderProperty {
    WAVE,
    RAINBOW,
    TINY_RAINBOW,
    /** 글자 색이 펼침 상태를 담은 코드다(bootstrap `Unfold`). 텍스트 색은 셰이더가 정한다. */
    UNFOLD
    ;

    val id get() = 1 shl ordinal

    companion object {
        fun properties(yamlArray: YamlArray?): Int {
            var result = 0
            yamlArray?.forEach {
                result = result or valueOf(it.asString().uppercase()).id
            }
            return result
        }
    }
}