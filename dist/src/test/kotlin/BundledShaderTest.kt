import kr.toxicity.hud.api.BetterHud
import kr.toxicity.hud.api.BetterHudAPI
import kr.toxicity.hud.api.BetterHudBootstrap
import kr.toxicity.hud.api.manager.ShaderManager
import java.io.File
import java.lang.reflect.Proxy
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class BundledShaderTest {
    private inline fun <reified T> fake(vararg answers: Pair<String, (Array<Any?>?) -> Any?>): T {
        val known = mapOf(*answers)
        return Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            known.getValue(method.name)(args)
        } as T
    }

    /** An old copy on the server once hid the new shader and the HUD showed its codes as colours. */
    @Test fun copiesInTheDataFolderAreIgnored() {
        val folder = createTempDirectory("hud").toFile()
        try {
            val copies = File(folder, "shaders/betterhud_26_3").apply { mkdirs() }
            for (kind in listOf("vsh", "fsh")) File(copies, "text.$kind").writeText("old copy")
            val bootstrap = fake<BetterHudBootstrap>("dataFolder" to { folder }, "resource" to { javaClass.getResourceAsStream("/${it!![0]}") })
            BetterHudAPI.inst(fake<BetterHud>("bootstrap" to { bootstrap }))
            for (type in ShaderManager.ShaderType.entries) {
                val bundled = javaClass.getResourceAsStream("/shaders/betterhud_26_3/text.${type.extension}")!!.bufferedReader().readLines()
                assertEquals(bundled, type.lines("betterhud_26_3"))
            }
        } finally {
            folder.deleteRecursively()
        }
    }
}
