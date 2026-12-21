package io.github.fyro.argus

import android.content.Context
import android.util.Log
import jcifs.CIFSContext
import jcifs.config.PropertyConfiguration
import jcifs.context.BaseContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbFile
import java.io.File
import java.util.Properties

/**
 * Envoie les clips protégés vers un dossier partagé Windows (SMB 2 et 3),
 * sans rien installer sur le PC.
 */
class PcUploader(private val context: Context) {

    data class Report(val sent: Int, val error: String?)

    private val settings = DashcamSettings(context)
    private val sentLog = File(context.filesDir, "envoyes-pc.txt")

    /** Vérifie l'accès au dossier ; renvoie null si tout va bien, sinon l'explication. */
    fun test(): String? = try {
        withShare { dir, base ->
            if (!dir.exists()) dir.mkdirs()
            val probe = SmbFile(base + ".argus-test", dir.context)
            probe.use {
                it.openOutputStream().use { out -> out.write("Argus".toByteArray()) }
                it.delete()
            }
        }
        null
    } catch (e: Exception) {
        Log.w(TAG, "Test du dossier partagé", e)
        ArgusApp.journal(context).write("Envoi vers le PC : test échoué", e)
        explain(e)
    }

    /** Envoie ce qui n'est pas encore parti. Ne s'arrête pas au premier fichier en erreur réseau. */
    fun run(): Report {
        val dirs = listOf(LoopStorage(settings.storageRoot()).lockedDir)
        val local = dirs.flatMap { it.listFiles()?.toList().orEmpty() }.associateBy { it.name }
        val plan = UploadPlan.select(
            local.values.map { UploadPlan.Local(it.name, it.length()) },
            readSent(),
        )
        if (plan.isEmpty()) return Report(0, null)
        var sent = 0
        return try {
            withShare { dir, base ->
                if (!dir.exists()) dir.mkdirs()
                for (item in plan) {
                    val file = local[item.name] ?: continue
                    if (!file.exists()) continue
                    upload(dir, base, file)
                    markSent(file.name)
                    sent++
                }
            }
            ArgusApp.journal(context).write("Envoi vers le PC : $sent fichier(s)")
            Report(sent, null)
        } catch (e: Exception) {
            Log.w(TAG, "Envoi vers le PC", e)
            ArgusApp.journal(context).write("Envoi vers le PC interrompu après $sent fichier(s)", e)
            Report(sent, explain(e))
        }
    }

    private fun upload(dir: SmbFile, base: String, file: File) {
        SmbFile(base + UploadPlan.partName(file.name), dir.context).use { part ->
            part.openOutputStream().use { out ->
                file.inputStream().use { it.copyTo(out, BUFFER) }
            }
            SmbFile(base + file.name, dir.context).use { target ->
                if (target.exists()) target.delete()
                part.renameTo(target)
            }
        }
        Log.i(TAG, "Envoyé au PC : ${file.name}")
    }

    private fun <T> withShare(block: (SmbFile, String) -> T): T {
        val target = SmbTarget.parse(settings.pcAddress)
            ?: throw IllegalArgumentException(context.getString(R.string.pc_error_address))
        val base = BaseContext(PropertyConfiguration(clientProperties()))
        try {
            val ctx: CIFSContext = base.withCredentials(authenticator())
            return SmbFile(target.url, ctx).use { block(it, target.url) }
        } finally {
            try {
                base.close()
            } catch (_: Exception) {
            }
        }
    }

    /** « PC\Alban » ou « Alban » ; un compte Microsoft s'écrit avec son adresse e-mail. */
    private fun authenticator(): NtlmPasswordAuthenticator {
        val raw = settings.pcUser.trim()
        val domain = raw.substringBefore('\\', "").takeIf { raw.contains('\\') }
        val user = raw.substringAfter('\\')
        return NtlmPasswordAuthenticator(domain, user, settings.pcPassword)
    }

    private fun clientProperties() = Properties().apply {
        setProperty("jcifs.smb.client.minVersion", "SMB202")
        setProperty("jcifs.smb.client.maxVersion", "SMB311")
        setProperty("jcifs.resolveOrder", "DNS,BCAST")
        setProperty("jcifs.smb.client.responseTimeout", "30000")
        setProperty("jcifs.smb.client.soTimeout", "35000")
        setProperty("jcifs.smb.client.connTimeout", "10000")
        setProperty("jcifs.smb.client.ipcSigningEnforced", "true")
    }

    private fun explain(e: Exception): String {
        val all = generateSequence<Throwable>(e) { it.cause }.joinToString(" ") { "${it.javaClass.simpleName} ${it.message}" }
        return context.getString(
            when {
                e is IllegalArgumentException -> R.string.pc_error_address
                all.contains("LOGON_FAILURE", true) || all.contains("Logon failure", true) -> R.string.pc_error_login
                all.contains("ACCESS_DENIED", true) || all.contains("Access is denied", true) -> R.string.pc_error_access
                all.contains("BAD_NETWORK_NAME", true) -> R.string.pc_error_share
                all.contains("UnknownHost", true) || all.contains("Failed to connect", true) ||
                    all.contains("timed out", true) || all.contains("ConnectException", true) -> R.string.pc_error_unreachable
                else -> R.string.pc_error_other
            },
        )
    }

    private fun readSent(): Set<String> =
        if (sentLog.exists()) sentLog.readLines().filter { it.isNotBlank() }.toSet() else emptySet()

    private fun markSent(name: String) {
        sentLog.appendText(name + "\n")
    }

    companion object {
        private const val TAG = "DashcamPcUpload"
        private const val BUFFER = 64 * 1024
    }
}
