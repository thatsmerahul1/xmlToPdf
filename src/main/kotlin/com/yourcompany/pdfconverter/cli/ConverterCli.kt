package com.yourcompany.pdfconverter.cli

import com.yourcompany.pdfconverter.model.ConversionMetrics
import com.yourcompany.pdfconverter.model.ConversionOptions
import com.yourcompany.pdfconverter.model.ConversionRequest
import com.yourcompany.pdfconverter.model.ConversionResult
import com.yourcompany.pdfconverter.model.FileType
import com.yourcompany.pdfconverter.service.ConversionService
import mu.KotlinLogging
import org.springframework.boot.CommandLineRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import java.nio.file.Paths
import kotlin.system.exitProcess

private val logger = KotlinLogging.logger {}

/**
 * Command-line interface for PDF conversion
 * Enable with: --cli.enabled=true
 */
@Component
@ConditionalOnProperty(name = ["cli.enabled"], havingValue = "true")
class ConverterCli(
    private val conversionService: ConversionService
) : CommandLineRunner {

    override fun run(vararg args: String) {
        logger.info { "Running CLI mode..." }

        if (args.isEmpty() || args[0] == "--help") {
            printUsage()
            exitProcess(0)
        }

        when (args[0]) {
            "convert" -> handleConvert(args)
            "benchmark" -> handleBenchmark(args)
            else -> {
                println("Unknown command: ${args[0]}")
                printUsage()
                exitProcess(1)
            }
        }

        exitProcess(0)
    }

    private fun handleConvert(args: Array<out String>) {
        var inputPath: String? = null
        var outputPath: String? = null
        var compress = false

        var i = 1
        while (i < args.size) {
            when {
                args[i].startsWith("--input=") -> {
                    inputPath = args[i].substringAfter("=")
                }
                args[i].startsWith("--output=") -> {
                    outputPath = args[i].substringAfter("=")
                }
                args[i] == "--compress" -> {
                    compress = true
                }
            }
            i++
        }

        if (inputPath == null) {
            println("Error: --input is required")
            printUsage()
            exitProcess(1)
        }

        val input = Paths.get(inputPath)
        val output = outputPath?.let { Paths.get(it) }

        val options = ConversionOptions(compress = compress)
        val request = ConversionRequest(
            inputPath = input,
            outputPath = output,
            options = options
        )

        println("Converting: $inputPath")
        if (compress) println("Compression: enabled")

        val result = conversionService.convertToPdf(request)

        when (result) {
            is ConversionResult.Success -> {
                println("\nConversion successful!")
                println("Output: ${result.outputPath}")
                println("\nMetrics:")
                result.metrics.toMap().forEach { (key, value) ->
                    println("  $key: $value")
                }
            }
            is ConversionResult.Error -> {
                println("\nConversion failed!")
                println("Error: ${result.message}")
                exitProcess(1)
            }
            else -> {
                println("\nUnexpected result type")
                exitProcess(1)
            }
        }
    }

    private fun handleBenchmark(args: Array<out String>) {
        println("Benchmark mode - processing sample files...")

        val sampleFiles = listOf(
            "samples/input/sample.xml",
            "samples/input/sample.txt",
            "samples/input/sample.tiff"
        )

        val results = mutableListOf<Pair<String, ConversionMetrics?>>()

        for (filePath in sampleFiles) {
            val path = Paths.get(filePath)
            if (!path.toFile().exists()) {
                println("Skipping $filePath (not found)")
                continue
            }

            println("\nBenchmarking: $filePath")

            val request = ConversionRequest(
                inputPath = path,
                options = ConversionOptions(compress = false)
            )

            val result = conversionService.convertToPdf(request)

            when (result) {
                is ConversionResult.Success -> {
                    results.add(filePath to result.metrics)
                    println("  ✓ Success - ${result.metrics.processingTime.seconds}s")
                }
                is ConversionResult.Error -> {
                    results.add(filePath to null)
                    println("  ✗ Failed - ${result.message}")
                }
                else -> {}
            }
        }

        println("\n=== Benchmark Summary ===")
        results.forEach { (file, metrics) ->
            if (metrics != null) {
                println("$file:")
                println("  Time: ${metrics.processingTime.seconds}s")
                println("  Pages: ${metrics.pageCount}")
                println("  Size: ${metrics.outputSize / 1024} KB")
            }
        }
    }

    private fun printUsage() {
        println("""
            PDF Converter CLI

            Usage:
              convert  - Convert a file to PDF
                --input=<path>   : Input file path (required)
                --output=<path>  : Output PDF path (optional)
                --compress       : Enable compression

              benchmark - Run performance benchmarks on sample files

              --help - Show this help message

            Examples:
              ./gradlew bootRun --args="convert --input=sample.xml --output=output.pdf --compress"
              ./gradlew bootRun --args="benchmark"
        """.trimIndent())
    }
}
