# 11 · Como preparar, executar e exportar o jogo

[Arquitetura](09-arquitetura.md) · [Validação](12-qualidade.md) · [Progresso](../PROGRESSO.md)

O projeto em `game/` foi importado com Godot `4.8.stable.official.6b1d9928d` no Windows. O APK de depuração foi exportado com os modelos 4.8, Android SDK com Build Tools 36.1.0 instalado e Temurin OpenJDK 21.0.12.1. A referência física é um Samsung Galaxy A52s com Android 14. O perfil iOS e o AAB de distribuição aguardam validação futura.

## Ferramentas

1. Git e [Godot 4.8 estável, edição padrão](https://godotengine.org/download/archive/4.8-stable/). Usar a mesma versão do editor e dos modelos de exportação. Verificar origem e integridade do download. No editor, instalar os modelos em **Editor → Manage Export Templates**.
2. Para Android, usar o assistente de SDK do editor ou configurar manualmente OpenJDK 17 e Android SDK seguindo a [documentação 4.8](https://docs.godotengine.org/en/4.8/tutorials/export/exporting_for_android.html). A lista documentada inclui platform-tools, build-tools 36.1.0, plataforma android-36, cmdline-tools latest, NDK 29.0.14206865 e CMake 3.22.1. Conferir as versões novamente ao iniciar M1.
3. Em configuração manual, indicar as pastas do JDK e SDK em **Editor Settings → Export → Android**. Conferir que a pasta do SDK contém platform-tools/adb. Executar java -version e adb version no ambiente configurado. Não assumir que o Java padrão do sistema é o selecionado no editor.
4. Para iOS, usar um Mac com Xcode, ferramentas de linha de comando, modelos iOS e equipe de desenvolvimento adequada ao aparelho. A [exportação oficial para iOS](https://docs.godotengine.org/en/4.8/tutorials/export/exporting_for_ios.html) exige macOS com Xcode. A máquina Windows pode desenvolver a base compartilhada e gerar Android.
5. Registrar no relatório do marco versão exata do editor, modelos, compiladores, SO anfitrião, arquitetura, ferramentas e aparelhos. Guardar segredos de assinatura em armazenamento local seguro ou cofre de CI. Não incluí-los nos exemplos do guia.

## Configuração do projeto e dos perfis

- `game/project.godot` carrega a cena de fundação com o renderizador Compatibility, interface adaptativa e controles localizados. A orientação móvel responde ao sensor. O relógio abre em pausa e também pausa ao sair do app. A preferência de idioma é local.
- O projeto declara **Android Debug**, **Android Release** e **iOS**. Android Debug gera APK com arm64-v8a e x86_64 e usa o identificador provisório `com.milmargens.prototype`. Para preparar o AAB, instale o modelo de compilação Android do projeto, configure assinatura de distribuição e revise o identificador de produção.
- Versionar project.godot, cenas, recursos, arquivos de identificadores persistentes exigidos pelo motor e export_presets.cfg revisado sem credenciais. Excluir cache .godot, credenciais de exportação, chaves, certificados, arquivos temporários, saídas e dados pessoais de testes.
- `game/tests/run_all.gd` verifica relógio, controles, idiomas, terrenos reproduzíveis, distribuição da cheia e recuperação de arquivos. O executor retorna 0 em sucesso e 1 em falha. O argumento `-- --verify-failure` provoca uma falha ao final para conferir o código de saída.
- A documentação abaixo pressupõe execução na raiz do repositório e Godot disponível pelo nome godot no PATH. No Windows, apontar para o executável de console, se for usado caminho completo. O caminho é local de cada máquina.

## Ciclo de desenvolvimento

Abrir o gerenciador de projetos do Godot, importar game/project.godot, esperar a importação e executar a cena principal com F5. Para reproduzir por terminal, seguir a [referência de linha de comando](https://docs.godotengine.org/en/4.8/tutorials/editor/command_line_tutorial.html).

~~~powershell
godot --version
godot --headless --path game --import
godot --headless --path game --script res://tests/run_all.gd
godot --path game
~~~

A importação precisa terminar antes dos testes e exportações. Conferir o código de saída e o resumo de falhas a cada etapa. Se o executável tiver nome diferente, usar o caminho real. O ensaio em janela serve para depuração. Provas de toque, suspensão, temperatura e desempenho dependem do aparelho.

## Android de teste

Com perfil e modelos configurados e aparelho de desenvolvimento autorizado, em PowerShell na raiz do repositório.

~~~powershell
New-Item -ItemType Directory -Force -Path builds/android
$apk = Join-Path (Get-Location).Path 'builds/android/mil-margens-debug.apk'
godot --headless --path game --export-debug "Android Debug" $apk
adb devices
adb install -r $apk
~~~

Confirmar o dispositivo correto antes da instalação. Se houver mais de um, indicar o destino com adb -s e o identificador local. Abrir pelo ícone, desativar rede, alternar idioma, girar, interromper e retomar. Conferir erros no depurador e logs filtrados. Não compartilhar identificadores pessoais em relatórios.

Para um telefone autorizado por depuração sem fio, usar `adb pair` com a porta da janela de pareamento e `adb connect` com a porta da tela principal da depuração. Em seguida usar `adb devices` para selecionar o telefone. O código temporário é informado no prompt de pareamento. Android Studio pode ficar fechado.

O ensaio com emulador API 36 confirmou instalação e entrada na cena. O SwiftShader do emulador apresentou erro de limite de uniforms no shader 3D. Use a saída do aparelho físico como referência visual desta etapa. [Registro técnico do Godot](https://github.com/godotengine/godot/issues/109550)

## Candidato Android

Verificar SDK alvo exigido no momento da distribuição, versão do aplicativo, incremento do código de versão, permissões mínimas e suporte às arquiteturas escolhidas. Configurar assinatura de distribuição fora do repositório e desativar depuração. O perfil Release deve ter formato AAB.

~~~powershell
New-Item -ItemType Directory -Force -Path builds/android
$aab = Join-Path (Get-Location).Path 'builds/android/mil-margens-release.aab'
godot --headless --path game --export-release "Android Release" $aab
~~~

Validar a assinatura e testar o pacote por ferramenta apropriada para app bundles ou canal interno autorizado. O AAB requer geração dos pacotes instaláveis. O comando adb install acima é para APK. Registrar tamanho, versão e soma de integridade da saída. Gerar o arquivo não autoriza envio à loja.

## iOS no Mac

1. Instalar a mesma versão do editor e modelos, selecionar o Xcode ativo e confirmar com xcodebuild -version. Importar o projeto e repetir os testes sem janela.
2. Em **Project → Export → iOS**, definir identificador do aplicativo, Team ID, ícones, versão e orientações. Exportar para uma pasta de saída vazia, fora de game/. Repetir com nova pasta para evitar sobrescrever ajustes de outro teste.
3. Abrir o projeto gerado no Xcode. Revisar assinatura, perfis, destino, orientações suportadas e implantação mínima. Selecionar iPhone físico e rodar a configuração de desenvolvimento.
4. Repetir o roteiro de suspensão, área segura, idioma, retomada e atualização. Conferir memória e tempo de quadro em Instruments. O simulador não substitui os testes de GPU e temperatura.
5. Para candidato, escolher configuração de distribuição, arquivar em **Product → Archive** e validar no Organizer. Manter artefatos de depuração da versão e registrar o resultado. Distribuição externa depende de autorização específica.

## Diagnóstico e automação

| Sintoma | Conferir primeiro | Ação segura |
|---|---|---|
| Projeto não abre | M1 existe? Caminho e versão corretos? | Conferir estado e abrir a raiz game/ correta. |
| Exportação não encontra modelo | Versão exata de editor e templates | Instalar o par compatível e repetir a importação. |
| Java ou SDK inválido | Caminhos realmente usados pelo editor e pacotes | Corrigir a configuração local sem alterar ferramentas de outro projeto. |
| APK rejeitado por assinatura | Identificador e certificado da instalação existente | Preservar saves. Usar pacote de teste separado ou assinatura anterior. Não desinstalar automaticamente. |
| iOS não assina | Team ID, perfil, aparelho e identificador | Ajustar no ambiente autorizado. Registrar bloqueio se faltar acesso. |
| Texto não muda | Importação dos catálogos, chave e idioma persistido | Executar teste de paridade e reabrir a ficha no novo idioma. |
| Só falha em aparelho | Renderizador, memória, escala de toque e suspensão | Reproduzir em cena mínima e anexar dados anonimizados ao marco. |

`.github/workflows/godot.yml` define importação e testes sem janela em Linux com a versão fixa. A execução local equivalente foi feita no Windows. A execução hospedada do workflow depende de enviar o repositório a um remoto com GitHub Actions. Exportações e assinatura de distribuição permanecem em etapas separadas.

[Guia oficial de exportação de projetos](https://docs.godotengine.org/en/4.8/tutorials/export/exporting_projects.html)
