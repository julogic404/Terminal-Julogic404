# Segurança

Não publique falhas de segurança em issues. Envie-as para **julogic404@gmail.com** (ou pelo separador *Security* do GitHub, se o reporte privado estiver activo), com a descrição, os passos para repetir e o impacto.

Só a versão mais recente do ramo `main` recebe correcções.

## Limitação conhecida
O módulo configura o repositório apt com `[trusted=yes]`, por isso o dispositivo **não verifica a assinatura** dos pacotes, mesmo que o repositório esteja assinado.
