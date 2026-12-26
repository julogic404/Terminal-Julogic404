# Termux: emulador e vista usam JNI e reflexão interna; não ofuscar.
-keep class com.termux.terminal.** { *; }
-keep class com.termux.view.** { *; }
# Método nativo do bootstrap: o nome tem de se manter
-keep class ao.julogic.terminal.ambiente.Bootstrap { *; }
