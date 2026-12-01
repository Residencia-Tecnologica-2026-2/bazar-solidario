# QR por brechó no ISAC

Cada conta de brechó recebe um QR assim que sua loja existe no cadastro. Use um endereço público estável baseado no identificador da loja. O mesmo endereço deve funcionar para contas já criadas e depois de renomear o brechó.

## Vendedor

Inclua a seção **QR do meu brechó** no perfil e na área de gestão. Mostre nome, QR, endereço legível e ações para copiar, baixar para impressão e abrir o catálogo. Gere a imagem dentro do aplicativo. No Android, o QR deve apontar para o endereço público HTTPS, que pode ser aberto com a câmera de qualquer celular.

## Visitante

Abra uma página pública da loja sem exigir login. Mostre nome, descrição, logo quando houver e as peças ativas daquela loja. Use paginação e estados de carga, falha e catálogo vazio. Ao tocar na peça, abra a ficha existente e use o fluxo de compra atual. Armazene o identificador da loja no endereço, mesmo quando o acesso vier de um link compartilhado.

## Back-end

Reaproveite o cadastro autenticado e a identidade estável de Loja. Adicione um catálogo público paginado por loja, filtrado pelo vendedor no banco e limitado a anúncios ativos. Reaproveite a resposta de peças. Não publique dados privados da conta, estoque de outros brechós ou anúncios inativos.

## Validação

Verifique duas lojas com catálogos distintos, uma URL desconhecida, uma loja sem anúncios ativos, o uso do QR fora do app e a continuidade para a ficha de produto. Antes do piloto presencial, valide também o endereço público em um celular sem sessão e defina como medir aberturas do QR, retornos e pedidos no evento.

## Como medir o piloto

Na feira, usar a origem do QR para contar aberturas do catálogo por banca. Após a feira, medir quantas visitas retornaram e quantos pedidos foram registrados a partir desse acesso. Definir antes do teste a janela de acompanhamento e distinguir abertura de link, visita de retorno e pedido confirmado. Essa instrumentação é uma etapa separada da entrega do QR e do catálogo.

## Publicação com Back4App

No app Back4App dedicado ao ISAC, crie a classe `CatalogoQrIsac` com
`chave` (String, índice único) e `catalogo` (Object). Desabilite todas as
permissões de classe para clientes. O Spring usa a chave administrativa
somente no servidor. Configure as variáveis do `backend/.env.example` e
ative `ISAC_BACK4APP_QR_ENABLED=true` no ambiente.

Se o ensaio local compartilhar o mesmo app Back4App com outro banco,
defina `ISAC_BACK4APP_QR_NAMESPACE` com um valor exclusivo, por exemplo
`apresentacao-local`. Isso separa catálogos de lojas com IDs iguais.
Deixe o valor vazio para manter as chaves da implantação existente.

A API lê a página vigente do banco transacional e só grava no Back4App
quando a página muda. As consultas públicas devolvem a cópia lida e
conferida pelo servidor. Isso preserva a conferência de estoque no mesmo
banco que recebe os pedidos. Para carregar todo o catálogo de uma loja
antes da feira, abra as páginas do catálogo até a última página; cada uma
será carregada sob demanda, inclusive a primeira página vazia.

Os anúncios de demonstração já cadastrados entram no QR da própria loja
quando estão ativos e com estoque. Se foram cadastrados em outro ambiente,
cadastre-os no ambiente do evento primeiro. Valores promocionais dependem
da configuração comercial escolhida para o evento.

## Homologação e migração do restante do ISAC

O teste de catálogo real é opt-in. No diretório backend, configure as
variáveis do app dedicado, defina `ISAC_BACK4APP_REAL_TEST=true` e execute
`./mvnw.cmd -Dtest=CatalogoQrBack4AppTest test`. O teste usa uma loja
fictícia e termina com o catálogo vazio.

Uma migração integral envolve usuários e papéis, lojas, categorias,
anúncios e fotos, encontros, pedidos e pagamentos. Antes do corte:

1. Fazer backup e inventário do PostgreSQL da implantação.
2. Importar dados de homologação preservando as chaves legadas usadas nos
   links e mapear as referências entre entidades.
3. Validar login e propriedade de lojas e anúncios. Definir como tratar
   senhas existentes antes de transferir dados pessoais.
4. Reproduzir reserva de estoque, idempotência e transições de pedidos e
   pagamentos. Exercitar compras concorrentes, cancelamento e webhook.
5. Comparar totais e referências entre os bancos e ensaiar a reversão
   antes de mudar a origem usada pela versão pública.
