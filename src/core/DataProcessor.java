package core;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DataProcessor {

    // Clase auxiliar para guardar cada fila del CSV
    public static class LabeledData implements Serializable {
        public String text;
        public int label; // 1 = Positivo, 0 = Negativo

        public LabeledData(String text, int label) {
            this.text = text;
            this.label = label;
        }
    }

    // Carga el vocabulario: "excelente" -> 0, "malo" -> 1, etc.
    public static Map<String, Integer> loadVocabulary(String path) throws IOException {
        Map<String, Integer> vocab = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            int index = 0;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                // Ignorar comentarios (#) y líneas vacías
                if (!line.isEmpty() && !line.startsWith("#")) {
                    vocab.put(line.toLowerCase(), index++);
                }
            }
        }
        System.out.println("Vocabulario cargado con " + vocab.size() + " palabras.");
        return vocab;
    }

    // Carga el dataset de entrenamiento o test
    public static List<LabeledData> loadDataset(String path) throws IOException {
        List<LabeledData> dataset = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line = br.readLine(); // Leer cabecera (frase,sentimiento) y saltarla
            
            while ((line = br.readLine()) != null) {
                // Separar por la última coma (para evitar romper frases que tengan comas intermedias)
                int lastCommaIndex = line.lastIndexOf(",");
                
                if (lastCommaIndex != -1) {
                    String textPart = line.substring(0, lastCommaIndex).trim();
                    String labelPart = line.substring(lastCommaIndex + 1).trim();

                    // Quitar comillas si existen: "frase" -> frase
                    if (textPart.startsWith("\"") && textPart.endsWith("\"")) {
                        textPart = textPart.substring(1, textPart.length() - 1);
                    }

                    try {
                        int label = Integer.parseInt(labelPart);
                        dataset.add(new LabeledData(textPart, label));
                    } catch (NumberFormatException e) {
                        System.err.println("Error parseando etiqueta en línea: " + line);
                    }
                }
            }
        }
        System.out.println("Dataset cargado desde " + path + " con " + dataset.size() + " registros.");
        return dataset;
    }
}