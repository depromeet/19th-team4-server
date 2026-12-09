package com.moun.app.api

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["com.moun.app"])
class PublicApiApplication

fun main(args: Array<String>) {
    runApplication<PublicApiApplication>(*args)
}
