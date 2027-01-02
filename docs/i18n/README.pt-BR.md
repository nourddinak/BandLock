<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**Mantenha seu Android no Wi-Fi rápido de 5 GHz (e 6 GHz).**
Impede que o Android caia para um ponto de acesso lento de 2,4 GHz com o mesmo nome de rede.

[**Baixar APK**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [Versão completa em inglês](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/pt-br.png" width="210" alt="Disponível no Google Play"></a>

<sub>A versão do Google Play mostra anúncios. O APK do GitHub não tem anúncios.</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 Versão para iPhone: estamos trabalhando nela.** O BandLock para iPhone está em desenvolvimento.
> **🔓 O BandLock 2 agora é de código aberto.** Todo o código está neste repositório.

<div>

## O problema

Muitos roteadores e repetidores transmitem o mesmo nome de rede em 2,4 GHz e 5 GHz. O Android vê uma só rede e muitas vezes escolhe a de 2,4 GHz, bem mais lenta. No celular de teste: ~2 Mbit/s em 2,4 GHz contra ~203 Mbit/s em 5 GHz com o BandLock.

## Recursos

- Fixa o celular no ponto de acesso de 5/6 GHz mais forte das redes escolhidas.
- Roaming inteligente entre roteador e repetidores (só se outro for ≥ 8 dB melhor).
- Retorno seguro: sem 5 GHz utilizável, o Android conecta normalmente e o BandLock volta a fixar quando o 5 GHz retorna.
- Várias redes, seletor com banda, canal, sinal e BSSID, teste de velocidade, bloco de Configurações rápidas e modo automático após reiniciar.
- Shizuku opcional para troca instantânea.

## Instalação

1. Baixe o BandLock.apk da versão mais recente.
2. Abra e permita a instalação.
3. Abra o BandLock e siga a configuração de 5 passos.

Requer Android 11 ou mais recente. [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## Privacidade

Sem anúncios, sem análises, sem contas. O app só usa a internet para o teste de velocidade que você inicia, a verificação de atualizações (GitHub) e os relatórios de falhas (Firebase Crashlytics): se o BandLock travar, só são enviados o erro, o modelo do celular e a versão do Android, nunca nomes de Wi-Fi, MACs ou senhas. O Firebase também recebe um ID de instalação aleatório, não vinculado a você. Os relatórios podem ser desativados nas Configurações. A senha do Wi-Fi é criptografada com o Android Keystore e nunca sai do celular.

## Limitações

Se o Android preferir a sua própria cópia salva da rede, o BandLock pede que você a esqueça uma vez. Escolha a localização “Durante o uso do app” (“Só esta vez” interrompe o bloqueio).

---

Licença MIT — código aberto.

</div>
