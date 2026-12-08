# cyberDEX 🐧

Espelhamento de tela Android para Android por Wi-Fi local.

## Versão 0.4.0 — Wi-Fi Fix Alpha

### Como conectar
1. Instale o mesmo APK nos dois aparelhos.
2. Conecte os dois à mesma rede Wi-Fi (não use rede de convidados com isolamento de clientes).
3. No aparelho que vai RECEBER, abra **Receber transmissão**. Aguarde aparecer **Servidor ativo**, o IP e o código de seis dígitos.
4. No aparelho que vai ENVIAR, abra **Transmitir tela**, aceite a permissão de captura, digite o IP mostrado no receptor e o código.
5. Mantenha a notificação do cyberDEX ativa durante a transmissão.

Se o transmissor não conectar, confirme que os dois estão na mesma rede/sub-rede, que o roteador não isola clientes e que o IP foi digitado sem espaços. O receptor precisa permanecer aberto.

### Alterações desta versão
- Declaração explícita do serviço Android como MediaProjection foreground service, incluindo a permissão específica exigida nas versões recentes do Android.
- Inicialização do serviço com o tipo de foreground correto em Android 10+.
- Callback de encerramento da MediaProjection e mensagens de diagnóstico na notificação.
- Melhor descoberta do IP IPv4 do receptor e estado explícito de servidor ativo.
- Melhorias na leitura/validação dos pacotes e na interface.
- Novo ícone de aplicativo Tux/cyberDEX (adaptativo e legado).

### Pipeline
MediaProjection → MediaCodec H.264 → TCP local → AES-256-GCM → MediaCodec decoder → SurfaceView.

### Limitações conhecidas
- Esta versão foi compilada no CI; ainda precisa de teste físico entre aparelhos Android específicos. Não há como declarar compatibilidade universal sem esses testes.
- O código PIN temporário é curto; use somente em rede local confiável.
- Ainda não há descoberta automática, taxa de bits adaptativa, áudio, reconexão automática nem transporte USB.
- O USB direto depende de papéis USB host/device e suporte real dos aparelhos; cabo sozinho não equivale a HDMI.
- Resolução alvo limitada a 1280 px de largura e 24 FPS / 1,5 Mbps para aliviar aparelhos modestos.

Min SDK: Android 5.0 (API 21). Build: JDK 17, Gradle 8.7, Android Gradle Plugin 8.6.1.
