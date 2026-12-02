// SPDX-License-Identifier: Apache-2.0
package quality

import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtImportDirective
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtPrimaryConstructor
import org.jetbrains.kotlin.psi.KtSecondaryConstructor
import org.jetbrains.kotlin.psi.KtTreeVisitorVoid
import java.io.File

/**
 * Checks file size, parameter counts and module import boundaries using the Kotlin PSI, so commas
 * in generics, lambdas and strings are never mistaken for parameters.
 *
 * Parameter limits follow common Kotlin linting defaults: functions and lambdas take at most
 * [MAX_FUNCTION_PARAMETERS], constructors at most [MAX_CONSTRUCTOR_PARAMETERS]. Data class
 * constructors are exempt because their parameters are the data. In `@Composable` functions only
 * parameters without a default value count, so optional `modifier` and styling parameters, which
 * the Compose API guidelines ask for, never push a component over the limit.
 */
internal object KotlinBoundaryScanner {
    fun scan(root: File, modules: List<String>): Map<String, Int> {
        val violations = sortedMapOf<String, Int>()
        KotlinSourceParser().use { parser ->
            modules.forEach { module ->
                // [module] is the folder, such as modules/core; the rules below use the module name.
                val name = module.substringAfterLast('/')
                File(root, "$module/src").walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { source ->
                    val path = source.relativeTo(root).invariantSeparatorsPath
                    val text = source.readText()
                    val lines = text.lines().size
                    if (lines > MAX_LINES) violations["lines|$path"] = lines
                    val parsed = parser.parse(source.name, text)
                    val pkg = parsed.packageFqName.asString()
                    if (name == "app" && !isAppPackage(pkg, path)) violations["package|$path|$pkg"] = 1
                    val uiLayer = sortedMapOf<String, Int>()
                    fun checkUiLayer(import: String) {
                        if (!UiLayerRules.applies(path)) return
                        val rule = UiLayerRules.violation(pkg, import, UiLayerRules.isViewModel(path)) ?: return
                        uiLayer[rule] = (uiLayer[rule] ?: 0) + 1
                    }
                    if (UiValueRules.applies(name, path)) {
                        UiValueRules.count(parsed).forEach { (kind, count) -> violations["$kind|$path"] = count }
                    }
                    parsed.accept(object : KtTreeVisitorVoid() {
                        override fun visitNamedFunction(function: KtNamedFunction) {
                            val composable = function.annotationEntries.any { it.shortName?.asString() == "Composable" }
                            val counted = if (composable) {
                                function.valueParameters.count { !it.hasDefaultValue() }
                            } else {
                                function.valueParameters.size
                            }
                            inspect(
                                function,
                                function.name ?: "anonymous",
                                function.valueParameters,
                                counted,
                                MAX_FUNCTION_PARAMETERS,
                            )
                            super.visitNamedFunction(function)
                        }
                        override fun visitPrimaryConstructor(constructor: KtPrimaryConstructor) {
                            val owner = constructor.getContainingClassOrObject()
                            if (!(owner is KtClass && owner.isData())) {
                                inspect(
                                    constructor,
                                    "constructor",
                                    constructor.valueParameters,
                                    constructor.valueParameters.size,
                                    MAX_CONSTRUCTOR_PARAMETERS,
                                )
                            }
                            super.visitPrimaryConstructor(constructor)
                        }
                        override fun visitSecondaryConstructor(constructor: KtSecondaryConstructor) {
                            inspect(
                                constructor,
                                "constructor",
                                constructor.valueParameters,
                                constructor.valueParameters.size,
                                MAX_CONSTRUCTOR_PARAMETERS,
                            )
                            super.visitSecondaryConstructor(constructor)
                        }
                        override fun visitLambdaExpression(expression: KtLambdaExpression) {
                            inspect(
                                expression,
                                "lambda",
                                expression.valueParameters,
                                expression.valueParameters.size,
                                MAX_FUNCTION_PARAMETERS,
                            )
                            super.visitLambdaExpression(expression)
                        }
                        override fun visitImportDirective(directive: KtImportDirective) {
                            checkReference(directive.importedFqName?.asString().orEmpty())
                            checkUiLayer(directive.importedFqName?.asString().orEmpty())
                            super.visitImportDirective(directive)
                        }
                        override fun visitDotQualifiedExpression(expression: KtDotQualifiedExpression) {
                            // Imports are checked once as complete names, not again as partial qualifiers.
                            if (generateSequence(expression.parent) { it.parent }.none { it is KtImportDirective }) {
                                checkReference(expression.text)
                            }
                            super.visitDotQualifiedExpression(expression)
                        }

                        // The key lists every declared parameter type so a baseline entry identifies one
                        // exact signature; the value is the counted parameters.
                        private fun inspect(
                            element: KtElement,
                            name: String,
                            parameters: List<KtParameter>,
                            counted: Int,
                            limit: Int,
                        ) {
                            if (counted <= limit) return
                            val owners = generateSequence(element.parent) {
                                it.parent
                            }.filterIsInstance<KtNamedDeclaration>()
                                .mapNotNull { it.name }.toList().reversed().joinToString(".")
                            val types = parameters.joinToString(",") {
                                it.typeReference?.text.orEmpty().filterNot(Char::isWhitespace)
                            }
                            violations["arity|$path|$owners.$name($types)"] = counted
                        }
                        private fun checkReference(reference: String) {
                            val forbidden =
                                forbiddenPrefixes(module, path).firstOrNull { reference.startsWith(it) } ?: return
                            violations["dependency|$path|$forbidden"] = 1
                        }
                    })
                    uiLayer.forEach { (rule, count) -> violations["$rule|$path"] = count }
                }
            }
        }
        return violations
    }

    private fun forbiddenPrefixes(module: String, path: String): List<String> =
        if (module == "app") emptyList() else moduleRules(module, path) + APP_PACKAGES

    private fun moduleRules(module: String, path: String): List<String> {
        val sdk = listOf("com.google.firebase.", "com.android.billingclient.", "io.appwrite.")
        return when (module) {
            "core" ->
                sdk +
                    listOf(
                        "android.",
                        "androidx.",
                        "com.donnclab.kinetiframe.ui.",
                        "com.donnclab.kinetiframe.data.",
                        "com.donnclab.kinetiframe.engine.",
                        "com.donnclab.kinetiframe.designsystem.",
                    )

            "engine" ->
                sdk +
                    listOf(
                        "androidx.compose.",
                        "com.donnclab.kinetiframe.ui.",
                        "com.donnclab.kinetiframe.data.",
                        "com.donnclab.kinetiframe.designsystem.",
                    ) +
                    if (path.contains("/math/")) listOf("android.", "androidx.", "java.io.") else emptyList()

            "data" -> listOf(
                "androidx.compose.",
                "com.donnclab.kinetiframe.ui.",
                "com.donnclab.kinetiframe.engine.",
                "com.donnclab.kinetiframe.designsystem.",
            )

            // Story planning is platform-neutral: it may use core records and nothing that owns
            // Android graphics, files, a rig runtime or a screen.
            "director" -> sdk + listOf(
                "android.",
                "androidx.",
                "com.donnclab.kinetiframe.ui.",
                "com.donnclab.kinetiframe.data.",
                "com.donnclab.kinetiframe.engine.",
                "com.donnclab.kinetiframe.media.",
                "com.donnclab.kinetiframe.actors.",
                "com.donnclab.kinetiframe.studio.",
                "com.donnclab.kinetiframe.presentation.",
                "com.donnclab.kinetiframe.designsystem.",
            )

            // Provider clients are pure Kotlin too: they speak HTTP and return bytes or director
            // records, and never touch a screen, a file store or Android graphics.
            "ai" -> sdk + listOf(
                "android.",
                "androidx.",
                "com.donnclab.kinetiframe.ui.",
                "com.donnclab.kinetiframe.data.",
                "com.donnclab.kinetiframe.engine.",
                "com.donnclab.kinetiframe.media.",
                "com.donnclab.kinetiframe.actors.",
                "com.donnclab.kinetiframe.studio.",
                "com.donnclab.kinetiframe.presentation.",
                "com.donnclab.kinetiframe.designsystem.",
            )

            // Screens reach storage through their ViewModel. Tests may still build real stores on a
            // temporary folder to drive a ViewModel end to end.
            "presentation" -> if ("/src/main/" in path) listOf("com.donnclab.kinetiframe.data.") else emptyList()

            "media" -> LOGIC_ONLY + listOf("com.donnclab.kinetiframe.data.", "com.donnclab.kinetiframe.engine.")

            "actors", "studio" -> LOGIC_ONLY

            "designsystem" ->
                sdk +
                    listOf(
                        "com.donnclab.kinetiframe.core.",
                        "com.donnclab.kinetiframe.engine.",
                        "com.donnclab.kinetiframe.data.",
                        "com.donnclab.kinetiframe.ui.",
                        "com.donnclab.kinetiframe.presentation.",
                        "com.donnclab.kinetiframe.domain.",
                        "com.donnclab.kinetiframe.models.",
                        "androidx.lifecycle.",
                    )

            else -> emptyList()
        }
    }

    // Logic modules hold no screens: their UI lives in presentation. Compose geometry and graphics
    // types stay allowed here because the compose check already counts them.
    private val LOGIC_ONLY = listOf(
        "com.donnclab.kinetiframe.presentation.",
        "com.donnclab.kinetiframe.designsystem.",
        "com.donnclab.kinetiframe.ui.",
        "androidx.compose.runtime.",
        "androidx.compose.foundation.",
        "androidx.compose.material",
        "androidx.lifecycle.",
    )

    private const val ROOT = "com.donnclab.kinetiframe"

    // The app module's own package below the root. Library modules sit below app and never
    // reference it.
    private const val APP_NAVIGATION = "$ROOT.navigation"
    private val APP_PACKAGES = listOf("$APP_NAVIGATION.")

    // Layer-named packages the app module no longer uses. `engine`, `data` and `core` are module
    // names, and `ui`, `domain` and `models` group by layer instead of by feature.
    private val RETIRED_APP_PACKAGES = listOf("core", "data", "domain", "engine", "models", "ui").map { "$ROOT.$it" }

    /**
     * Whether app code may live in [pkg]. Its main code is only the entry point in the root
     * package and `navigation`, since every screen lives in presentation. Its tests may still use
     * the feature packages of the code they test.
     */
    private fun isAppPackage(pkg: String, path: String): Boolean = when {
        RETIRED_APP_PACKAGES.any { pkg == it || pkg.startsWith("$it.") } -> false
        "/src/main/" in path -> pkg == ROOT || pkg == APP_NAVIGATION || pkg.startsWith("$APP_NAVIGATION.")
        else -> true
    }

    private const val MAX_LINES = 500
    const val MAX_FUNCTION_PARAMETERS = 6
    const val MAX_CONSTRUCTOR_PARAMETERS = 7
}
