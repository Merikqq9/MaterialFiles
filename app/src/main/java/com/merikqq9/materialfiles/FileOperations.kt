package com.merikqq9.materialfiles

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

object FileOperations {
    fun copyDocument(resolver: ContentResolver, source: DocumentFile, targetDir: DocumentFile): DocumentFile {
        val name = source.name ?: "file"
        if (source.isDirectory) {
            val target = targetDir.createDirectory(name) ?: error("Не удалось создать папку $name")
            source.listFiles().forEach { copyDocument(resolver, it, target) }
            return target
        }
        val mime = source.type ?: "application/octet-stream"
        val target = targetDir.createFile(mime, name) ?: error("Не удалось создать файл $name")
        resolver.openInputStream(source.uri).use { input ->
            requireNotNull(input) { "Не удалось прочитать $name" }
            resolver.openOutputStream(target.uri, "w").use { output ->
                requireNotNull(output) { "Не удалось записать $name" }
                input.copyTo(output)
                output.flush()
            }
        }
        return target
    }

    fun deleteRecursively(document: DocumentFile): Boolean {
        if (document.isDirectory) {
            document.listFiles().forEach { deleteRecursively(it) }
        }
        return document.delete()
    }

    fun createZip(
        context: Context,
        resolver: ContentResolver,
        sources: List<DocumentFile>,
        destination: DocumentFile,
        archiveName: String,
        password: CharArray?
    ): DocumentFile {
        require(sources.isNotEmpty()) { "Нечего архивировать" }
        val staging = File(context.cacheDir, "zip-stage-${System.nanoTime()}")
        val zip = File(context.cacheDir, "archive-${System.nanoTime()}.zip")
        staging.mkdirs()
        try {
            val staged = sources.map { source ->
                val safeName = (source.name ?: "file").replace("/", "_")
                val stagedFile = File(staging, safeName)
                copyToLocal(resolver, source, stagedFile)
                stagedFile
            }
            val parameters = ZipParameters().apply {
                compressionMethod = CompressionMethod.DEFLATE
                if (password != null && password.isNotEmpty()) {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                }
            }
            val zipFile = if (password != null && password.isNotEmpty()) ZipFile(zip, password) else ZipFile(zip)
            staged.filter { it.isDirectory }.forEach { zipFile.addFolder(it, parameters) }
            val stagedFiles = staged.filterNot { it.isDirectory }
            if (stagedFiles.isNotEmpty()) zipFile.addFiles(stagedFiles, parameters)
            val target = destination.createFile("application/zip", archiveName) ?: error("Не удалось создать архив")
            FileInputStream(zip).use { input ->
                resolver.openOutputStream(target.uri, "w").use { output ->
                    requireNotNull(output) { "Не удалось открыть файл архива" }
                    input.copyTo(output)
                }
            }
            return target
        } finally {
            staging.deleteRecursively()
            zip.delete()
        }
    }

    fun extractZip(
        context: Context,
        resolver: ContentResolver,
        archive: DocumentFile,
        destination: DocumentFile,
        password: CharArray?
    ) {
        val localZip = File(context.cacheDir, "extract-${System.nanoTime()}.zip")
        val outputDir = File(context.cacheDir, "unzipped-${System.nanoTime()}")
        try {
            resolver.openInputStream(archive.uri).use { input ->
                requireNotNull(input) { "Не удалось прочитать архив" }
                FileOutputStream(localZip).use { output -> input.copyTo(output) }
            }
            outputDir.mkdirs()
            val zip = if (password != null && password.isNotEmpty()) ZipFile(localZip, password) else ZipFile(localZip)
            zip.extractAll(outputDir.absolutePath)
            outputDir.listFiles()?.forEach { copyLocalToDocument(resolver, it, destination) }
        } finally {
            localZip.delete()
            outputDir.deleteRecursively()
        }
    }

    private fun copyToLocal(resolver: ContentResolver, source: DocumentFile, target: File) {
        if (source.isDirectory) {
            target.mkdirs()
            source.listFiles().forEach { child ->
                copyToLocal(resolver, child, File(target, child.name ?: "item"))
            }
        } else {
            resolver.openInputStream(source.uri).use { input ->
                requireNotNull(input) { "Не удалось прочитать ${source.name}" }
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
        }
    }

    private fun copyLocalToDocument(resolver: ContentResolver, source: File, targetDir: DocumentFile) {
        if (source.isDirectory) {
            val target = targetDir.createDirectory(source.name) ?: error("Не удалось создать папку ${source.name}")
            source.listFiles()?.forEach { copyLocalToDocument(resolver, it, target) }
        } else {
            val target = targetDir.createFile("application/octet-stream", source.name) ?: error("Не удалось создать ${source.name}")
            FileInputStream(source).use { input ->
                resolver.openOutputStream(target.uri, "w").use { output ->
                    requireNotNull(output) { "Не удалось записать ${source.name}" }
                    input.copyTo(output)
                }
            }
        }
    }
}
