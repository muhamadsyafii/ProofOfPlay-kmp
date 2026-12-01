package com.apex.proofofplay

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform