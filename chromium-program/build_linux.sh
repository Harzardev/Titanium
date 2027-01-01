#!/bin/bash
# build_linux.sh <folder with libcef.so> <target>
cd "$(dirname "$0")"
clang -std=gnu17 -O2 -Wall -Wno-unused-parameter -Wno-parentheses -DCEF_API_VERSION=15000 -Iinclude-root host.c linux.c -L"$1" -lcef -lpthread -Wl,-rpath,'$ORIGIN' -s -o "$2"
