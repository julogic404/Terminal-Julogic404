    .section .rodata
    .global jl_zip
    .global jl_zip_fim
    .balign 16
jl_zip:
    .incbin "bootstrap.zip"
jl_zip_fim:
    .section .note.GNU-stack,"",%progbits
