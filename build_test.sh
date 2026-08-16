#!/bin/bash
echo "implementation(\"androidx.car.app:app:1.4.0\")" >> app/build.gradle.kts
gradle :app:compileDebugKotlin
