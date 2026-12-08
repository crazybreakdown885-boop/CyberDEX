# cyberDEX 0.9.0

## Modo desktop\nO receptor agora oferece um dock leve, gaveta de aplicativos instalados e alternância para modo monitor em tela cheia. Os aplicativos são iniciados pelo Android do próprio receptor; janelas livres simultâneas dependem do suporte de desktop/freeform da ROM e não são forçadas pelo app.\n\n## Novidades
- Interface inicial redesenhada.
- Receptor em tela cheia e vídeo ocupando toda a área disponível.
- Painel de pareamento some quando o vídeo começa; toque na tela para mostrar/ocultar os controles.
- O receptor trata EOF como encerramento da sessão, libera o decoder e volta a aguardar uma nova conexão.
- Receptor lista IPs por Wi-Fi e USB/RNDIS, permite filtrar o transporte e copiar o IP.
- Transmissor oferece Automático, Wi-Fi e USB/RNDIS.
- Decoder aguarda um buffer de entrada em vez de descartar quadros quando a fila está cheia.

## Wi-Fi
Abra o receptor e depois inicie a transmissão. Use descoberta automática ou o IP/PIN do receptor.

## USB
Selecione USB/RNDIS nos dois aparelhos. O receptor mostra o IP USB se o Android tiver criado uma interface de rede USB. Copie esse IP e informe no transmissor.
O RNDIS depende do suporte do kernel/ROM, da função tethering USB e dos papéis host/device. Não é um modo USB universal; sem IP RNDIS não existe uma rede TCP para transportar o vídeo.

## Limitação
EOF significa que o outro lado fechou o socket ou a conexão caiu. O receptor agora trata isso como fim de sessão e aguarda reconexão, mas a causa física (cabo, Wi-Fi, encerramento do serviço ou falha do encoder) ainda precisa ser diagnosticada no aparelho se continuar acontecendo. Áudio ainda não está implementado.

## 0.9.2 — Surface lifecycle

- O servidor TCP do receptor não é mais encerrado quando a `SurfaceView` é destruída/recriada.
- A sessão ativa é fechada durante a recriação da superfície; o listener permanece disponível para reconexão.
- O APK desta revisão depende da validação do workflow Android e de teste real entre os aparelhos.
