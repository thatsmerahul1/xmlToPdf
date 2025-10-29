package com.yourcompany.pdfconverter

import com.yourcompany.pdfconverter.config.ConverterConfig
import mu.KotlinLogging
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication

private val logger = KotlinLogging.logger {}

@SpringBootApplication
@EnableConfigurationProperties(ConverterConfig::class)
class Application

fun main(args: Array<String>) {
    logger.info { "Starting XML/Text/TIFF to PDF Converter Application..." }
    runApplication<Application>(*args)
}
