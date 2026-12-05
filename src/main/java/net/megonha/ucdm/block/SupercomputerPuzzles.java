package net.megonha.ucdm.block;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

/**
 * The four locks of the Vortex supercomputer, always in this order: a binary number to convert, a number sequence to
 * continue, a Caesar cipher to break and a riddle. Each is drawn from the computer's seed, so it is the same until it
 * is solved; answers are checked on the server, ignoring case, accents and spaces, in Portuguese or English.
 */
public final class SupercomputerPuzzles {
    private SupercomputerPuzzles() { }
    public static final int STAGES = 4;
    public record Puzzle(Component prompt, List<String> answers) {
        public boolean accepts(String answer) {
            String given = normalize(answer);
            return !given.isEmpty() && answers.stream().anyMatch(a -> normalize(a).equals(given));
        }
    }
    static final String[] WORDS = {"NUCLEO", "VORTEX", "DRAGAO", "CIRCUITO", "PRISAO", "ENERGIA", "LIBERDADE", "MEMORIA", "VIOLETA", "CODIGO"};
    /** Riddle keys with their accepted answers (Portuguese and English). */
    static final String[][] RIDDLES = {
            {"keyboard", "teclado", "keyboard"},
            {"hole", "buraco", "hole"},
            {"electricity", "eletricidade", "energia", "corrente", "electricity", "energy", "current"},
            {"memory", "memoria", "memory"},
            {"shadow", "sombra", "shadow"},
            {"echo", "eco", "echo"}};

    public static String normalize(String text) {
        String plain = Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return plain.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    public static Puzzle make(int stage, long seed) {
        RandomSource random = RandomSource.create(seed * 31 + stage * 7919L);
        return switch (stage) {
            case 0 -> {   // binary to decimal
                int n = 20 + random.nextInt(231);
                String bits = String.format("%8s", Integer.toBinaryString(n)).replace(' ', '0');
                yield new Puzzle(Component.translatable("supercomputer.ucdm.puzzle.binary", bits), List.of(String.valueOf(n)));
            }
            case 1 -> {   // continue the sequence
                long[] terms = new long[6];
                int kind = random.nextInt(4);
                long a = 2 + random.nextInt(9), b = 2 + random.nextInt(6);
                for (int i = 0; i < 6; i++) terms[i] = switch (kind) {
                    case 0 -> a + b * i;                                   // arithmetic
                    case 1 -> a * (long) Math.pow(2 + b % 2, i);           // geometric, ratio 2 or 3
                    case 2 -> (long) (i + a) * (i + a);                    // consecutive squares
                    default -> i < 2 ? (i == 0 ? a : b) : terms[i - 1] + terms[i - 2];   // Fibonacci-like
                };
                String shown = terms[0] + ", " + terms[1] + ", " + terms[2] + ", " + terms[3] + ", " + terms[4] + ", ?";
                yield new Puzzle(Component.translatable("supercomputer.ucdm.puzzle.sequence", shown), List.of(String.valueOf(terms[5])));
            }
            case 2 -> {   // Caesar cipher
                String word = WORDS[random.nextInt(WORDS.length)];
                int shift = 1 + random.nextInt(5);
                StringBuilder coded = new StringBuilder();
                for (char c : word.toCharArray()) coded.append((char) ('A' + (c - 'A' + shift) % 26));
                yield new Puzzle(Component.translatable("supercomputer.ucdm.puzzle.cipher", coded.toString(), shift), List.of(word));
            }
            default -> {  // riddle
                String[] riddle = RIDDLES[random.nextInt(RIDDLES.length)];
                yield new Puzzle(Component.translatable("supercomputer.ucdm.puzzle.riddle." + riddle[0]), List.of(riddle).subList(1, riddle.length));
            }
        };
    }
}
