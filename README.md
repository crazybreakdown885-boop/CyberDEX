# cyberDEX 🐧

Espelhamento Android-para-Android, sem nuvem, com Wi-Fi local e modo USB por rede RNDIS quando os dois aparelhos oferecem esse suporte.

## Versão 0.5.0 — Link Beta

### Wi-Fi
1. Instale o mesmo APK nos dois aparelhos.
2. Abra **Receber transmissão** no aparelho receptor.
3. No transmissor, toque em **Transmitir tela**, autorize a captura e use **Buscar automaticamente**. Se a busca não achar, digite o IP e o PIN mostrados no receptor.
4. Mantenha o receptor aberto e a notificação de transmissão ativa.

A descoberta automática usa broadcast UDP na rede local. Redes de convidados ou roteadores com isolamento entre clientes podem bloquear a busca e a conexão; nesse caso, use o IP manual.

### USB direto (RNDIS)
O cyberDEX agora aceita o mesmo fluxo TCP/H.264 através de uma interface de rede USB, quando o Android expõe USB tethering/RNDIS como rede IP. Conecte os aparelhos com cabo/adaptador OTG compatível, ative a função de tethering USB nas configurações do Android que atua como dispositivo USB e confira se o receptor mostra um endereço identificado como **USB/RNDIS**. Digite esse IP no transmissor. O aplicativo não consegue ativar tethering por conta própria.

**Limitação importante:** Android não oferece a todo aplicativo acesso universal ao barramento USB bruto entre dois celulares. O modo RNDIS só funciona se os papéis host/device, o kernel e a ROM dos dois aparelhos criarem uma interface de rede USB. Se não aparecer IP USB/RNDIS no receptor, esse cabo/adaptador/ROM não expôs uma conexão de dados compatível; o app não pode fabricar essa interface. Não é HDMI nem captura de vídeo externa.

### Opções
- Busca automática do receptor na rede local (UDP).
- Perfis Econômico, Equilibrado e Alta.
- Ajuste adaptativo de bitrate em resposta ao tempo de envio.
- Exibição de IPs por interface, distinguindo Wi-Fi/rede de USB/RNDIS.
- Pareamento com PIN e AES-GCM.
- Decoder não repassa flags internos do encoder como flags de entrada do decodificador.

### Pipeline
MediaProjection → MediaCodec H.264 → TCP local (Wi-Fi ou interface IP USB/RNDIS) → AES-GCM → MediaCodec decoder → SurfaceView.

Min SDK: Android 5.0 (API 21). A compilação e a compatibilidade física precisam ser verificadas em cada combinação de aparelho/ROM. Áudio ainda não está implementado.
