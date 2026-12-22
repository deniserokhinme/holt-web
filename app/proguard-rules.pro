# R8 rules for the release build (see build.gradle.kts).
#
# Holt Web itself uses no reflection: the manifest's activity, receiver and provider are kept by
# the Android Gradle plugin, the add-on talks JSON (org.json), and GeckoView and androidx bring
# their own consumer rules. So little is needed here.

# Readable stack traces in crash reports: file names and line numbers stay.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
