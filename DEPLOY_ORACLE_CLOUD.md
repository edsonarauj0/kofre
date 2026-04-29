# Deploy gratuito na Oracle Cloud

Hoje a forma mais simples para o seu projeto é usar **uma VM Always Free** da Oracle e rodar tudo com Docker:

- backend Spring Boot
- MySQL
- Redis
- Caddy para HTTPS

O Oracle Free Tier oficial oferece recursos `Always Free` que **não expiram**, incluindo compute AMD e Ampere A1. A Oracle também informa que:

- é preciso cartão para verificação na criação da conta
- a conta deve ficar ativa, porque recursos ociosos podem ser suspensos

Fontes oficiais:

- [Oracle Cloud Free Tier](https://www.oracle.com/cloud/free/)
- [Always Free resources](https://docs.oracle.com/iaas/Content/FreeTier/resourceref.htm)
- [Criar primeira instância Linux](https://docs.oracle.com/en/learn/first-oci-linux-instance/)
- [Telegram Bot API: setWebhook](https://core.telegram.org/bots/api)

## 1. Criar a VM gratuita

No painel da Oracle:

1. `Compute` -> `Instances` -> `Create instance`
2. Imagem: `Ubuntu`
3. Shape:
   - `VM.Standard.E2.1.Micro`, ou
   - `VM.Standard.A1.Flex`
4. Marque uma shape `Always Free`
5. Gere ou envie sua chave SSH
6. Crie a instância

Observação:
- a Oracle documenta até `2` micro VMs AMD ou até `4 OCPUs / 24 GB RAM` totais em `Ampere A1`, dentro do limite free

## 2. Abrir as portas

Você precisa liberar:

- `22` para SSH
- `80` para HTTP
- `443` para HTTPS

Faça isso:

1. Na `VCN`/`Security List` da instância, crie regras de entrada para `80` e `443`
2. Na VM, rode:

```bash
sudo ufw allow 22
sudo ufw allow 80
sudo ufw allow 443
sudo ufw enable
```

## 3. Apontar um domínio

O Telegram exige webhook em `HTTPS` público. O jeito mais limpo é:

1. comprar ou usar um domínio seu
2. criar um registro `A` apontando para o IP público da VM

Exemplo:

```text
api.seudominio.com -> IP_PUBLICO_DA_VM
```

## 4. Subir o projeto na VM

Conecte por SSH:

```bash
ssh ubuntu@IP_PUBLICO_DA_VM
```

Instale Docker:

```bash
sudo apt update
sudo apt install -y docker.io docker-compose-plugin git
sudo usermod -aG docker $USER
newgrp docker
```

Clone o projeto:

```bash
git clone URL_DO_SEU_REPOSITORIO kofre
cd kofre
```

## 5. Ajustar os arquivos de deploy

Os templates já estão prontos em:

- [compose.yml](/D:/Projetos/kofre/deploy/oracle/compose.yml:1)
- [Caddyfile](/D:/Projetos/kofre/deploy/oracle/Caddyfile:1)

Edite o `Caddyfile`:

```text
SEU_DOMINIO_AQUI
```

Troque pelo seu domínio real, por exemplo:

```text
api.seudominio.com
```

Edite o `compose.yml` e troque:

- `altere_esta_senha`
- `altere_root_tambem`
- `altere_este_jwt_com_64_chars_ou_mais`
- `TELEGRAM_BOT_TOKEN`
- `TELEGRAM_WEBHOOK_SECRET`
- `TELEGRAM_BOT_USERNAME`
- opcional: `TELEGRAM_ALLOWED_USER_ID`

## 6. Subir os containers

Na VM:

```bash
cd ~/kofre/deploy/oracle
docker compose up -d --build
```

Verifique:

```bash
docker compose ps
docker compose logs -f backend
```

## 7. Registrar o webhook do Telegram

Depois que o domínio estiver respondendo em HTTPS:

```text
https://api.telegram.org/botSEU_TOKEN/setWebhook?url=https://api.seudominio.com/webhook/telegram&secret_token=SEU_WEBHOOK_SECRET&drop_pending_updates=true
```

Depois consulte:

```text
https://api.telegram.org/botSEU_TOKEN/getWebhookInfo
```

## 8. O que esperar

Quando isso estiver pronto:

- o Telegram vai conseguir chamar seu backend
- `/conectar CODIGO` vai começar a funcionar
- o bot poderá responder mensagens sem depender do seu PC ligado

## Observações importantes

- Se você não tiver domínio, o caminho alternativo é usar um túnel HTTPS, mas para Oracle o ideal é domínio + Caddy.
- O `Caddy` emite certificado TLS automaticamente quando o DNS já aponta para a VM.
- O backend já foi preparado para usar a porta por variável `PORT`, então ele funciona bem nesse modelo.
