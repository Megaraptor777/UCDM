# Instruções do projeto

- A cada atualização solicitada pelo usuário, incremente `mod_version` em
  `gradle.properties` e atualize as referências à versão no `README.md`.
- Versionamento `MAIOR.MENOR.CORREÇÃO` (a partir de `0.1.0`; antes disso ia de
  `0.0.2` a `0.0.67`), conforme o tamanho da atualização:
  - alteração boba ou pequena (correções, ajustes de texto, balanceamento):
    +1 no terceiro número (`0.1.0` → `0.1.1`);
  - alteração importante (sistema ou conteúdo novo relevante): +1 no segundo
    número, zerando o terceiro (`0.1.3` → `0.2.0`);
  - alteração que muda MUITA coisa de forma extrema (big update): +1 no
    primeiro número, zerando os outros (`0.4.2` → `1.0.0`).
  - Quando uma atualização junta mudanças de tamanhos diferentes, vale a maior.
- Incremente uma vez por atualização, não a cada edição, compilação ou correção
  realizada durante a mesma tarefa. Mantenha os builds reproduzíveis.
