package com.moun.app.api

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["com.moun.app"])
@ConfigurationPropertiesScan
class PublicApiApplication

fun main(args: Array<String>) {
    runApplication<PublicApiApplication>(*args)
}
