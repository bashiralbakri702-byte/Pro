package com.example

import com.example.ai.AiIntentClassifier
import com.example.ai.AiStreamingProjectParser
import com.example.php.engine.LocalPhpHttpServer
import com.example.php.engine.PhpHttpRequest
import com.example.php.engine.PhpInterpreter
import com.example.php.engine.PhpPdoBridge
import com.example.php.engine.PhpRuntimeException
import com.example.ui.sqlite.SqliteInspectorHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class SecurityAndAiAuditUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // ── 1. AI Assistant Intent Classification (Fixes unsolicited project on "مرحبا") ──

    @Test
    fun `greetings and casual Arabic messages do not trigger project generation`() {
        val casualInputs = listOf(
            "مرحبا",
            "مرحباً!",
            "السلام عليكم",
            "أهلاً بك",
            "كيف حالك؟",
            "من أنت؟",
            "شكرا لك",
            "hi",
            "hello",
            "how are you",
            "ما هو PHP؟",
            "ما الفرق بين GET و POST؟",
        )
        casualInputs.forEach { prompt ->
            assertFalse(
                "Prompt '$prompt' should NOT trigger project generation",
                AiIntentClassifier.shouldGenerateProject(prompt, hasExistingProjectInSession = false),
            )
            assertFalse(
                "Prompt '$prompt' should NOT trigger project generation even when a project exists",
                AiIntentClassifier.shouldGenerateProject(prompt, hasExistingProjectInSession = true),
            )
        }
    }

    @Test
    fun `explicit build requests trigger project generation`() {
        val buildInputs = listOf(
            "أنشئ لي متجر إلكتروني بسيط",
            "اصنع نظام إدارة مهام مع SQLite",
            "صمم صفحة تسجيل دخول احترافية",
            "build a php blog with sqlite",
            "create a calculator web app",
        )
        buildInputs.forEach { prompt ->
            assertTrue(
                "Prompt '$prompt' SHOULD trigger project generation",
                AiIntentClassifier.shouldGenerateProject(prompt, hasExistingProjectInSession = false),
            )
        }
    }

    @Test
    fun `follow-up edit prompts trigger generation only when a project already exists`() {
        assertFalse(
            AiIntentClassifier.shouldGenerateProject(
                "أضف الوضع الداكن",
                hasExistingProjectInSession = false,
            ),
        )
        assertTrue(
            AiIntentClassifier.shouldGenerateProject(
                "أضف الوضع الداكن",
                hasExistingProjectInSession = true,
            ),
        )
    }

    // ── 2. AI Streaming Parser Safety & Fallback Control ──

    @Test
    fun `parser does not convert chat code snippet into project when markdown fallback is disabled`() {
        val chatReply = """
            أهلاً بك! إليك مثال سريع على الطباعة في PHP:
            ```php
            <?php echo "مرحبا"; ?>
            ```
        """.trimIndent()

        val result = AiStreamingProjectParser.parse(
            rawStream = chatReply,
            isComplete = true,
            allowMarkdownFallback = false,
        )
        assertNull("Chat code snippet should not be treated as a full project", result.project)
        assertTrue(result.replyText.contains("أهلاً بك"))
    }

    @Test
    fun `parser sanitizes directory traversal paths inside AI generated project blocks`() {
        val stream = """
            تم إنشاء المشروع.
            <<<PROJECT>>>
            NAME: اختبار
            SUMMARY: وصف
            ENTRY: index.php
            <<<FILE: ../../etc/passwd>>>
            blocked
            <<<END_FILE>>>
            <<<FILE: pages/../index.php>>>
            <?php echo "ok"; ?>
            <<<END_FILE>>>
            <<<END_PROJECT>>>
        """.trimIndent()

        val parsed = AiStreamingProjectParser.parse(stream, isComplete = true)
        assertNotNull(parsed.project)
        val paths = parsed.project!!.files.map { it.path }
        assertTrue("No generated path may contain '..'", paths.none { it.contains("..") })
        assertTrue("No generated path may start with '/'", paths.none { it.startsWith("/") })
    }

    // ── 3. Path Confinement (Blocks Sibling-Directory Prefix Bypass) ──

    @Test
    fun `PhpPdoBridge rejects sibling directory prefix bypass and parent traversal`() {
        val base = tempFolder.newFolder("workspace")
        val projectRoot = File(base, "proj").apply { mkdirs() }
        val siblingRoot = File(base, "proj_secret").apply { mkdirs() }
        File(siblingRoot, "leak.sqlite").writeText("secret")

        // Sibling prefix bypass attempt: .../proj/../proj_secret/leak.sqlite
        try {
            PhpPdoBridge.resolveSafeDbFile(projectRoot, "../proj_secret/leak.sqlite", "index.php", 1)
            fail("Expected PhpRuntimeException for sibling-directory traversal")
        } catch (_: PhpRuntimeException) {
            // Expected
        }

        // Standard traversal attempt
        try {
            PhpPdoBridge.resolveSafeDbFile(projectRoot, "../../outside.db", "index.php", 1)
            fail("Expected PhpRuntimeException for parent traversal")
        } catch (_: PhpRuntimeException) {
            // Expected
        }

        // Valid child path inside project root succeeds
        val safeFile = PhpPdoBridge.resolveSafeDbFile(projectRoot, "data/app.sqlite", "index.php", 1)
        assertTrue(safeFile.canonicalPath.startsWith(projectRoot.canonicalPath + File.separator))
    }

    @Test
    fun `LocalPhpHttpServer rejects sibling directory prefix bypass`() {
        val base = tempFolder.newFolder("http_root")
        val projectRoot = File(base, "site").apply { mkdirs() }
        val siblingRoot = File(base, "site_private").apply { mkdirs() }
        val indexFile = File(projectRoot, "index.php").apply { writeText("<?php echo 'ok'; ?>") }
        File(siblingRoot, "secret.txt").writeText("TOP_SECRET")

        val server = LocalPhpHttpServer()
        try {
            server.start(
                projectId = "test-proj",
                projectRoot = projectRoot,
                entryFile = "index.php",
                preferredPort = 0,
                displayErrors = false,
                onLog = {},
            )

            val resolvedSecret = server.resolveTargetFile("../site_private/secret.txt")
            assertNull("Sibling directory prefix bypass must return null", resolvedSecret)

            val resolvedValid = server.resolveTargetFile("index.php")
            assertEquals(indexFile.canonicalFile, resolvedValid)
        } finally {
            server.stop()
        }
    }

    // ── 4. SQLite Inspector Identifier & Column Type Hardening ──

    @Test
    fun `SqliteInspectorHelper quotes identifiers and enforces column type allowlist`() {
        assertEquals("\"users\"", SqliteInspectorHelper.quoteIdentifier("users"))
        assertEquals(
            "\"bad\"\"; DROP TABLE users; --\"",
            SqliteInspectorHelper.quoteIdentifier("bad\"; DROP TABLE users; --"),
        )
        assertEquals("INTEGER", SqliteInspectorHelper.sanitizeColumnType("integer"))
        assertEquals("REAL", SqliteInspectorHelper.sanitizeColumnType(" REAL "))
        assertEquals(
            "TEXT",
            SqliteInspectorHelper.sanitizeColumnType("TEXT); DROP TABLE users; --"),
        )
    }

    // ── 5. PHP Engine Runtime Additions & XSS-Safe Error Banner ──

    @Test
    fun `PHP interpreter executes newly added stdlib helpers and escapes HTML in fatal error banner`() {
        val projectRoot = tempFolder.newFolder("php_runtime")
        val okScript = File(projectRoot, "helpers.php").apply {
            writeText(
                """
                <?php
                ${'$'}sum = array_sum([10, 20, 12]);
                ${'$'}valid = filter_var('dev@example.com', FILTER_VALIDATE_EMAIL) ? 'yes' : 'no';
                ${'$'}clean = strip_tags('<b>Hello</b>');
                ${'$'}hash = password_hash('s3cret', 1);
                ${'$'}verified = password_verify('s3cret', ${'$'}hash) ? 'ok' : 'fail';
                echo "${'$'}sum|${'$'}valid|${'$'}clean|${'$'}verified";
                ?>
                """.trimIndent(),
            )
        }

        val interpreter = PhpInterpreter(ConcurrentHashMap())
        val req = PhpHttpRequest(
            method = "GET",
            requestUri = "/helpers.php",
            scriptPath = okScript.absolutePath,
            queryParams = emptyMap(),
            postParams = emptyMap(),
            cookies = emptyMap(),
            headers = emptyMap(),
            rawBody = "",
            serverPort = 8080,
        )
        val exec = interpreter.executeScript(projectRoot, okScript, req, displayErrors = true)
        assertTrue("No PHP errors expected: ${exec.errors}", exec.errors.isEmpty())
        assertEquals("42|yes|Hello|ok", exec.body.trim())

        // Verify fatal error banner HTML-escapes untrusted characters in exception message
        val errScript = File(projectRoot, "err.php").apply {
            writeText("""<?php throw new Exception('<script>alert(1)</script>'); ?>""")
        }
        val errExec = interpreter.executeScript(
            projectRoot,
            errScript,
            req.copy(scriptPath = errScript.absolutePath, requestUri = "/err.php"),
            displayErrors = true,
        )
        assertFalse("Raw <script> tag must be escaped in error HTML", errExec.body.contains("<script>"))
        assertTrue("Escaped &lt;script&gt; must appear in error HTML", errExec.body.contains("&lt;script&gt;"))
    }

    // ── 6. Final Comprehensive Audit: Session, Cookie, Redirect, Hashing & Crash Guards ──

    @Test
    fun `PhpExecutionContext sanitizes untrusted session IDs and blocks cookie injection`() {
        val valid = "abcDEF_1234-5678"
        assertEquals(valid, com.example.php.engine.PhpExecutionContext.sanitizeSessionId(valid))

        val malicious = listOf(
            null,
            "",
            "short",
            "abc12345; Domain=evil.com",
            "abc12345\r\nSet-Cookie: admin=1",
            "../etc/passwd",
            "a".repeat(80),
        )
        malicious.forEach { raw ->
            val sanitized = com.example.php.engine.PhpExecutionContext.sanitizeSessionId(raw)
            assertTrue(
                "Sanitized session ID '$sanitized' must match strict safe pattern",
                Regex("^[a-zA-Z0-9_-]{8,64}$").matches(sanitized),
            )
            assertFalse("Malicious input '$raw' must not be reused verbatim", sanitized == raw)
        }
    }

    @Test
    fun `PHP engine enforces HttpOnly SameSite cookies, blocks dangerous redirects, and uses PBKDF2 password hashing`() {
        val projectRoot = tempFolder.newFolder("php_security_final")
        val script = File(projectRoot, "sec.php").apply {
            writeText(
                """
                <?php
                session_start();
                setcookie('prefs', 'dark');
                header('Location: javascript:alert(1)');
                ${'$'}hash = password_hash('myPass!2026', 1);
                ${'$'}okNew = password_verify('myPass!2026', ${'$'}hash) ? 'yes' : 'no';
                ${'$'}badPass = password_verify('wrong', ${'$'}hash) ? 'yes' : 'no';
                ${'$'}decoded = urldecode('100%');
                ${'$'}unlinkRoot = unlink('.') ? 'deleted' : 'blocked';
                echo "${'$'}hash|${'$'}okNew|${'$'}badPass|${'$'}decoded|${'$'}unlinkRoot";
                ?>
                """.trimIndent(),
            )
        }

        val interpreter = PhpInterpreter(ConcurrentHashMap())
        val req = PhpHttpRequest(
            method = "GET",
            requestUri = "/sec.php",
            scriptPath = script.absolutePath,
            queryParams = emptyMap(),
            postParams = emptyMap(),
            cookies = mapOf("PHPSESSID" to "evil; Domain=attacker.test"),
            headers = emptyMap(),
            rawBody = "",
            serverPort = 8080,
        )

        val exec = interpreter.executeScript(projectRoot, script, req, displayErrors = false)
        assertTrue("No runtime errors expected: ${exec.errors}", exec.errors.isEmpty())
        assertNull("javascript: Location redirect must be blocked", exec.headers["Location"])
        assertTrue("Project root must remain intact", projectRoot.exists())

        val parts = exec.body.trim().split("|")
        assertEquals(5, parts.size)
        assertTrue("password_hash must emit PBKDF2 format", parts[0].startsWith("\$pbkdf2\$"))
        assertEquals("yes", parts[1])
        assertEquals("no", parts[2])
        assertEquals("100%", parts[3])
        assertEquals("blocked", parts[4])

        val sessionCookie = exec.setCookies.firstOrNull { it.startsWith("PHPSESSID=") }
        assertNotNull("PHPSESSID cookie must be emitted", sessionCookie)
        assertFalse("Injected PHPSESSID must be replaced", sessionCookie!!.contains("attacker.test"))
        assertTrue("PHPSESSID must include HttpOnly", sessionCookie.contains("HttpOnly"))
        assertTrue("PHPSESSID must include SameSite=Lax", sessionCookie.contains("SameSite=Lax"))

        val prefsCookie = exec.setCookies.firstOrNull { it.startsWith("prefs=") }
        assertNotNull("prefs cookie must be emitted", prefsCookie)
        assertTrue("setcookie must include HttpOnly", prefsCookie!!.contains("HttpOnly"))
        assertTrue("setcookie must include SameSite=Lax", prefsCookie.contains("SameSite=Lax"))
    }

    @Test
    fun `PHP interpreter gracefully stops infinite recursion and cyclic inheritance without crashing JVM`() {
        val projectRoot = tempFolder.newFolder("php_crash_guards")
        val interpreter = PhpInterpreter(ConcurrentHashMap())

        val recursionScript = File(projectRoot, "recurse.php").apply {
            writeText("<?php function boom() { return boom(); } boom(); ?>")
        }
        val recReq = PhpHttpRequest(
            method = "GET",
            requestUri = "/recurse.php",
            scriptPath = recursionScript.absolutePath,
            queryParams = emptyMap(),
            postParams = emptyMap(),
            cookies = emptyMap(),
            headers = emptyMap(),
            rawBody = "",
            serverPort = 8080,
        )
        val recExec = interpreter.executeScript(projectRoot, recursionScript, recReq, displayErrors = false)
        assertEquals(500, recExec.statusCode)
        assertTrue("Recursion limit should be recorded as an error", recExec.errors.isNotEmpty())

        val cycleScript = File(projectRoot, "cycle.php").apply {
            writeText(
                """
                <?php
                class A extends B { public ${'$'}x = 1; }
                class B extends A { public ${'$'}y = 2; }
                ${'$'}obj = new A();
                echo ${'$'}obj->x;
                ?>
                """.trimIndent(),
            )
        }
        val cycExec = interpreter.executeScript(
            projectRoot,
            cycleScript,
            recReq.copy(scriptPath = cycleScript.absolutePath, requestUri = "/cycle.php"),
            displayErrors = false,
        )
        assertEquals(200, cycExec.statusCode)
        assertEquals("1", cycExec.body.trim())
    }

    @Test
    fun `resolveAppCheckProviderMode picks reCAPTCHA on real devices running debug APK without injected token`() {
        // 1. Streaming emulator / CI launch with FIREBASE_APPCHECK_DEBUG_TOKEN extra -> Debug provider
        assertEquals(
            com.example.ai.AppCheckProviderMode.DEBUG_PROVIDER,
            com.example.ai.resolveAppCheckProviderMode(
                isDebugBuild = true,
                intentDebugToken = "test-debug-token-uuid",
                hasPreviouslyInjectedDebugToken = false,
                recaptchaSiteKey = "6LdSiteKey",
            ),
        )

        // 2. Subsequent emulator launch where debug token was previously injected -> Debug provider
        assertEquals(
            com.example.ai.AppCheckProviderMode.DEBUG_PROVIDER,
            com.example.ai.resolveAppCheckProviderMode(
                isDebugBuild = true,
                intentDebugToken = null,
                hasPreviouslyInjectedDebugToken = true,
                recaptchaSiteKey = "6LdSiteKey",
            ),
        )

        // 3. Physical Android phone running app-debug.apk directly from launcher -> reCAPTCHA provider
        assertEquals(
            com.example.ai.AppCheckProviderMode.RECAPTCHA_PROVIDER,
            com.example.ai.resolveAppCheckProviderMode(
                isDebugBuild = true,
                intentDebugToken = null,
                hasPreviouslyInjectedDebugToken = false,
                recaptchaSiteKey = "6LdSiteKey",
            ),
        )

        // 4. Release build -> always reCAPTCHA provider
        assertEquals(
            com.example.ai.AppCheckProviderMode.RECAPTCHA_PROVIDER,
            com.example.ai.resolveAppCheckProviderMode(
                isDebugBuild = false,
                intentDebugToken = "ignored-in-release",
                hasPreviouslyInjectedDebugToken = true,
                recaptchaSiteKey = "6LdSiteKey",
            ),
        )
    }
}


