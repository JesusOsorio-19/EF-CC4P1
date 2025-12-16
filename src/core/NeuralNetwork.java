package core;

import java.io.Serializable;
import java.util.Random;

public class NeuralNetwork implements Serializable {
    private static final long serialVersionUID = 1L; // Importante para guardar el modelo
    
    // Arquitectura
    private int inputSize;
    private int hiddenSize;
    private int outputSize;
    
    // Pesos y estados
    private double[] weights;
    private double[] hiddenLayerOutput; // Salida de capa oculta
    private double[] finalOutput;       // Salida final
    private double[] hiddenLayerGradients; 
    private double[] outputLayerGradients;

    // Configuración
    private double learningRate = 0.5;

    public NeuralNetwork(int inputSize, int hiddenSize, int outputSize) {
        this.inputSize = inputSize;
        this.hiddenSize = hiddenSize;
        this.outputSize = outputSize;
        
        // Inicializar arrays
        this.hiddenLayerOutput = new double[hiddenSize];
        this.finalOutput = new double[outputSize];
        this.hiddenLayerGradients = new double[hiddenSize];
        this.outputLayerGradients = new double[outputSize];
        
        // Inicializar pesos aleatorios (Entrada->Oculta + Oculta->Salida)
        int totalWeights = (inputSize * hiddenSize) + (hiddenSize * outputSize);
        this.weights = new double[totalWeights];
        initializeWeights();
    }

    private void initializeWeights() {
        Random rand = new Random();
        for (int i = 0; i < weights.length; i++) {
            weights[i] = rand.nextDouble() * 2 - 1; // Rango [-1, 1]
        }
    }

    // Función de activación Sigmoide
    private double sigmoid(double x) {
        return 1 / (1 + Math.exp(-x));
    }

    // Forward Propagation (Predicción)
    public double[] forward(double[] inputs) {
        // 1. Capa Oculta
        int wIndex = 0;
        for (int h = 0; h < hiddenSize; h++) {
            double sum = 0;
            for (int i = 0; i < inputSize; i++) {
                sum += inputs[i] * weights[wIndex++];
            }
            hiddenLayerOutput[h] = sigmoid(sum);
        }

        // 2. Capa de Salida
        for (int o = 0; o < outputSize; o++) {
            double sum = 0;
            for (int h = 0; h < hiddenSize; h++) {
                sum += hiddenLayerOutput[h] * weights[wIndex++];
            }
            finalOutput[o] = sigmoid(sum);
        }
        
        return finalOutput;
    }

    // Backpropagation (Entrenamiento de un solo caso)
    public void train(double[] inputs, double[] expectedOutput) {
        // Primero hacemos forward para tener los estados actuales
        forward(inputs);

        // 1. Calcular gradientes de salida (Error * Derivada Sigmoide)
        for (int o = 0; o < outputSize; o++) {
            double error = expectedOutput[o] - finalOutput[o];
            outputLayerGradients[o] = error * finalOutput[o] * (1 - finalOutput[o]);
        }

        // 2. Calcular gradientes de capa oculta
        int wIndex = inputSize * hiddenSize; // Inicio de pesos ocultos->salida
        for (int h = 0; h < hiddenSize; h++) {
            double sumError = 0;
            for (int o = 0; o < outputSize; o++) {
                sumError += weights[wIndex + (o * hiddenSize) + h] * outputLayerGradients[o];
            }
            hiddenLayerGradients[h] = hiddenLayerOutput[h] * (1 - hiddenLayerOutput[h]) * sumError;
        }

        // 3. Actualizar Pesos (Oculta -> Salida)
        wIndex = inputSize * hiddenSize;
        for (int o = 0; o < outputSize; o++) {
            for (int h = 0; h < hiddenSize; h++) {
                weights[wIndex++] += learningRate * outputLayerGradients[o] * hiddenLayerOutput[h];
            }
        }

        // 4. Actualizar Pesos (Entrada -> Oculta)
        wIndex = 0;
        for (int h = 0; h < hiddenSize; h++) {
            for (int i = 0; i < inputSize; i++) {
                weights[wIndex++] += learningRate * hiddenLayerGradients[h] * inputs[i];
            }
        }
    }
    
    // Getters y Setters necesarios
    public void setLearningRate(double rate) { 
        this.learningRate = rate; 
    }

    public double[][] getInputWeights() {
        // Convertir array plano a matriz [hiddenSize][inputSize]
        double[][] inputWeights = new double[hiddenSize][inputSize];
        int wIndex = 0;
        
        for (int h = 0; h < hiddenSize; h++) {
            for (int i = 0; i < inputSize; i++) {
                inputWeights[h][i] = weights[wIndex++];
            }
        }
        
        return inputWeights;
    }

    public double[] getWeights() {
        return weights.clone(); // Retorna copia para evitar modificaciones externas
    }
    
    public void setWeights(double[] newWeights) {
        if (newWeights.length != this.weights.length) {
            throw new IllegalArgumentException(
                "Los pesos deben tener longitud " + this.weights.length + 
                " pero recibí " + newWeights.length
            );
        }
        this.weights = newWeights.clone();
        System.out.println("✓ Pesos actualizados (" + newWeights.length + " valores)");
    }
    
    public void saveModel(String filepath) throws java.io.IOException {
        // Crear directorio si no existe
        java.io.File file = new java.io.File(filepath);
        file.getParentFile().mkdirs();
        
        java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(
            new java.io.FileOutputStream(filepath)
        );
        out.writeObject(this);
        out.close();
        System.out.println("✓ Modelo guardado en: " + filepath);
    }
    
    public static NeuralNetwork loadModel(String filepath) 
            throws java.io.IOException, ClassNotFoundException {
        java.io.ObjectInputStream in = new java.io.ObjectInputStream(
            new java.io.FileInputStream(filepath)
        );
        NeuralNetwork model = (NeuralNetwork) in.readObject();
        in.close();
        System.out.println("✓ Modelo cargado desde: " + filepath);
        return model;
    }

    public static boolean modelExists(String filepath) {
        return new java.io.File(filepath).exists();
    }
}