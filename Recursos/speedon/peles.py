"""
O lado de cada peça do Speedon, texel por texel, lido da imagem de referência: a primeira coluna fica na frente dele e a primeira linha, em cima. Só o que está
aqui decide o lado; as outras faces saem dele e das vistas de cima e de frente (ver pintura.py).
a dourado, b dourado claro, d dourado escuro, l ferrugem, L laranja, e creme, E creme claro, f creme escuro; C c D Y as linhas de luz; K W o olho; N a narina.
"""
LADO = dict(
    torax=("aabbbbaaaabbaa", "abbbaaaaaaLLLL", "aabaaadaLLLLYD", "aaaaadaaLLLDYC", "aaaLLLLLDcYCaa", "aCcYYcCCaaaaaa", "LLLLLaaaaaabba", "aaaaaaaaaaLLLL", "abaaaaLLLLcaaa", "ffefeLLLLfffff"),
    barriga=("efeeeeeeeeeffe", "eeeEEEEEEeeeee", "eeEEEEEEEEeeee", "ffeeeeeeeeeeff"),
    bacia=("aaDbbaaaaaabbbaa", "aaDbbbaaaaaabbaa", "aaabbbaaaaaaaaaa", "aaaaaaaaaaaaaaaa", "aaLLLLLaaaaaaaaa", "aaffffLLLLLaaLLL", "eeeeeeffffLLLLLL", "eeeeeeeeeeffffff", "eeeEEEEEeeeeeeee", "eeEEEEEEEEeeeeee", "eeeeeeeeeeeeeeee"),
    ventre=("eeeeeeeeeeeeee", "eeeEEEEEEEeeee", "eeEEEEEEEEEeee", "ffeeeeeeeeeeff"),
    pescoco1=("abbbaaaa", "aabbaaaa", "aaabbada", "aaaabaaa", "LLaaaLLL", "LLLLCYcC", "fLLLLfff", "eeefffee", "eEeeeeee", "eEEeeeee"),
    pescoco2=("eedddaaa", "eeedddaa", "eeeeddLa", "eEeeeLLa", "eEeefLdb", "eEeeLLbb", "eEeeLLab", "eEeLLabb", "eeeLLaba", "eeeLLdaa", "eeLLLaab", "eeLLdaab"),
    cranio=("LLbLLLabab", "LddLLLLdba", "lLLKWLLLaa", "lllLLLLLaa", "aaaaabbaLa", "aabaaabaad", "ddaadaaabd"),
    focinho=("aaaaaabbdd", "aNadLLLLLL", "aaaLabbaal", "aaaLaabaaa", "dddLdddddd"), nuca=("add", "daa", "dLa", "LLd", "LLa", "dLL", "eLd"), queixo_fundo=("eefeeeeee", "eeeeefeee", "EeeeeeeeE"), queixo=("eeeeeeee", "EEeeeeEe"),
    coxa=("abbaaaaa", "abbbaaaa", "abbbaLaa", "abbaLLaa", "abbaaLaa", "abbdLLaa", "aabaLLba", "aabLLabb", "abbLLaba", "abaLLbaa", "aaaLLLda", "daLbLdfe", "dLLaLfee", "daLLafee", "dLLaaeee", "dLLaaeee"),
    coxa_tras=("baaab", "bbaaa", "abbaa", "abbaa", "aabba", "aabba", "aaaba", "aaaad", "ddddd"), perna=("ddLee", "dabLe", "dabLe", "aabLe", "abbLe", "abaLe", "abaLe", "abaLf", "aabaf", "aabaa", "aaaaa"), tarso=("aaaaa", "abaaa", "abbaa", "abbaa", "aabaa", "aabaa", "aabba", "aaaca", "aaDba", "aaaad", "daadd"),
    braco=("bbaa", "abba", "abad", "aabd", "aabd", "aabL", "daLL", "ddLL", "dLLL"), antebraco=("aLL", "abL", "aaL", "aab", "bab", "aba", "aab", "aad", "add"), palma=("aba", "aab", "aad"), dedo0=("aba", "aad", "ddl"), dedo1=("aba", "aad", "ddl"),
    cauda1=("aabbbaaabbb", "aabbbbaaaba", "aaaabbaaaaa", "aaaaaaaaaaa", "aaaaaabbaLL", "aaaaLLLLLLf", "LLLLLLeefee", "LLLeeeeeeee", "ffeeeeeeeee"), cauda2=("abbaaaabba", "aabbaaaaba", "aaaaabaaaa", "aaaaabLLCc", "LLLLLLLfff", "ffefffeeee", "eeeeeeeeee", "eefeeeeefe"),
    cauda3=("aabbaabba", "aaabbaaaa", "aaaaLLLCL", "LLLDcCCYf", "efCffeeee", "eeeeeefee"), cauda4=("aaabbbaaaabbba", "aaaaaaaaaaaaaa", "LLLLLLadaaaaaa", "eefeeeeeeeefee"),
    pe=("aabaaa", "aaaaaa", "dddddd"), dedo_m=("aaba", "adda"), dedo_f=("aaba", "adda"), esporao=("aa", "ab", "da"))
