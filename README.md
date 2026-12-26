# DailyOffice

Aplicativo Android de controle financeiro pessoal e empresarial, com foco em microempreendedores.

<p>
  <img src="docs/screenshots/inicio-escuro.png" width="240" alt="Tela inicial com o resultado da empresa, valores em aberto e limite do MEI">
  <img src="docs/screenshots/comprovante.png" width="240" alt="Comprovante fotografado com valor, data e documento reconhecidos">
  <img src="docs/screenshots/historico-escuro.png" width="240" alt="Histórico de lançamentos no modo escuro">
</p>

## O que o aplicativo faz

- **Início:** resultado da empresa, valores a receber e a pagar, limite do MEI no ano e resumo das contas pessoais.
- **Lançar:** registro com tipo, valor, data, forma de pagamento, detalhes e situação (em aberto ou não).
- **Escanear:** lê a foto de uma nota ou comprovante, da câmera ou da galeria, e sugere estabelecimento, total, data, itens e pagamento. Nada é salvo sem a sua conferência.
- **Histórico:** lançamentos agrupados por mês, com busca que ignora acentos, filtros, comprovante anexado, exclusão com confirmação e exportação em CSV.
- Acompanha o modo claro ou escuro do aparelho.

Os dados e as fotos ficam somente no aparelho. A leitura usa o Google ML Kit com o modelo incluído no APK e funciona sem internet.

## Regras financeiras

- Faturamento bruto não é lucro e não depende do recebimento do repasse: valores a receber já contam no resultado e no limite do MEI.
- Transferências entre contas próprias não são receita nem despesa.
- Aporte pessoal na empresa não é faturamento.
- Despesa da empresa paga pela pessoa física continua sendo despesa da empresa.
- Valores são guardados em centavos inteiros, até R$ 999.999.999,99 por lançamento.

### Limite do MEI

| Ano | Teto anual |
| --- | --- |
| até 2026 | R$ 81.000,00 |
| 2027 | R$ 110.000,00 |
| 2028 em diante | R$ 140.000,00 |

Os tetos de 2027 e 2028 vêm da [Lei Complementar 238/2026](https://www12.senado.leg.br/noticias/materias/2026/10/21/nova-lei-amplia-limite-de-faturamento-do-mei-e-preve-perdao-de-dividas). No ano de abertura, o teto é proporcional aos meses de atividade, contando o mês de abertura. O aplicativo começa com abertura em agosto de 2026; toque em **Ajustar** no cartão do limite para informar a data correta.

## Compilar

Requer JDK 17 e o Android SDK 35.

```sh
./gradlew testDebugUnitTest assembleDebug
```

O APK fica em `app/build/outputs/apk/debug/`. Cada execução do GitHub Actions também publica o arquivo `DailyOffice-APK`.

A versão de teste usa o identificador `com.baltdh.dailyoffice.teste` e não substitui uma instalação de produção.

## Tecnologia

Android nativo em Java, minSdk 26 e targetSdk 35, SQLite local com migrações que só acrescentam colunas, testes com JUnit e Robolectric.

## Limitações conhecidas

- A leitura depende da nitidez, da iluminação e do enquadramento da foto, e aceita apenas imagens (sem PDF).
- A lista de itens lida do comprovante pode sair incompleta; confira os detalhes antes de salvar.
- O CSV serve para consulta em planilha; ainda não há backup que possa ser restaurado.
- Um lançamento salvo não pode ser editado, apenas excluído e refeito.
- O resumo não substitui conferência humana nem apuração fiscal.

Não coloque chaves, notas ou comprovantes no Git.
