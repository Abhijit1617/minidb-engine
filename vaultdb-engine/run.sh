#!/usr/bin/env bash
set -e
mvn clean compile
mvn exec:java
