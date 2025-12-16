package core;

import java.io.Serializable;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;

public class TextClassifier implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private NeuralNetwork neuralNetwork;
    private Map<String, Integer> vocabulary; // Mapea "excelente" -> posición 0
    
    public TextClassifier(NeuralNetwork nn, Map<String, Integer> vocab) {
        this.neuralNetwork = nn;
        this.vocabulary = vocab;
    }

    private String normalizeText(String text) {
        // Remover acentos/tildes
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFD);
        normalized = normalized.replaceAll("[\\p{InCombiningDiacriticalMarks}]", "");
        return normalized.toLowerCase();
    }

    // Convierte "La comida es excelente" -> [0, 0, 1, 0, ... 1 ...]
    private double[] textToVector(String text) {
        double[] vector = new double[vocabulary.size()];
        String[] words = text.toLowerCase().split("\\s+");
        
        for (String word : words) {
            word = word.replaceAll("[^a-záéíóúñ]", "");
            
            // Buscar primero con acentos, luego sin acentos
            if (vocabulary.containsKey(word)) {
                int index = vocabulary.get(word);
                if (index >= 0 && index < vector.length) {
                    vector[index] = 1.0;
                }
            } else {
                // Intentar sin acentos
                String wordNormalized = normalizeText(word);
                for (String vocabWord : vocabulary.keySet()) {
                    if (normalizeText(vocabWord).equals(wordNormalized)) {
                        int index = vocabulary.get(vocabWord);
                        if (index >= 0 && index < vector.length) {
                            vector[index] = 1.0;
                        }
                        break;
                    }
                }
            }
        }
        return vector;
    }

    public void train(String text, int sentiment) {
        double[] input = textToVector(text);
        double[] target = { (double) sentiment };
        neuralNetwork.train(input, target);
    }

    public int predict(String text) {
        double[] input = textToVector(text);
        double[] output = neuralNetwork.forward(input);
        // Si es mayor a 0.5 es Positivo (1), si no Negativo (0)
        return output[0] >= 0.5 ? 1 : 0;
    }
    
    public NeuralNetwork getNeuralNetwork() {
        return neuralNetwork;
    }
}