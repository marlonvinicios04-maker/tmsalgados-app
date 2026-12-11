# T&M Salgados — App Android

App Android da T&M Salgados. Abre o site **https://tmsalgados.pages.dev** e, sem internet, usa a cópia guardada no próprio app (pasta `app/src/main/assets/www`).

## Link direto do APK
https://github.com/marlonvinicios04-maker/tmsalgados-app/releases/latest/download/TM-Salgados.apk

## Como gerar o APK
O GitHub gera o APK sozinho a cada envio para a branch `main`:
1. Aba **Actions** › **Gerar APK** › última execução (✅ verde).
2. Em **Artifacts**, baixe **TM-Salgados-APK** (vem em .zip; dentro está o `TM-Salgados.apk`).
3. Para gerar de novo sem mudar nada: **Actions › Gerar APK › Run workflow**.

## Atualizar o app
- Mudanças no conteúdo do site aparecem sozinhas no app (ele abre o site).
- Para lançar uma nova versão do APK, aumente `versionCode` e `versionName` em `app/build.gradle`.
- A chave `app/tmsalgados.keystore` permite instalar versões novas por cima da antiga. Não apague.
