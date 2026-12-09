# R8 9.5.29 (packageScope) repackages kotlin.text.StringsKt__StringBuilderKt out of kotlin.text while
# its package-private superclass StringsKt__IndentKt stays, crashing at startup with IllegalAccessError.
-keeppackagenames kotlin.text
