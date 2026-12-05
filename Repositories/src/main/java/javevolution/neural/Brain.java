package javevolution.neural;

/**
 * Feed-forward neural network with tanh activations. Weights are stored per target
 * neuron (all incoming weights of a neuron are contiguous), biases per neuron.
 *
 * <p>The same instance keeps its activation buffers between calls, so evaluating a
 * network in a simulation loop does not allocate.</p>
 */
public final class Brain {
    private final int[] layers;
    private final double[] weights;
    private final double[] biases;
    private final double[][] activations;
    private final int[] weightOffset;
    private final int[] biasOffset;

    public Brain(int[] layers, double[] weights, double[] biases) {
        if (layers == null || layers.length < 2) {
            throw new IllegalArgumentException("a network needs at least two layers");
        }
        for (int size : layers) {
            if (size <= 0 || size > 512) {
                throw new IllegalArgumentException("bad layer size: " + size);
            }
        }
        if (weights == null || weights.length != weightCount(layers)) {
            throw new IllegalArgumentException("weight count mismatch");
        }
        if (biases == null || biases.length != biasCount(layers)) {
            throw new IllegalArgumentException("bias count mismatch");
        }
        this.layers = layers.clone();
        this.weights = weights;
        this.biases = biases;
        this.activations = new double[layers.length][];
        this.weightOffset = new int[layers.length];
        this.biasOffset = new int[layers.length];
        for (int i = 0; i < layers.length; i++) {
            activations[i] = new double[layers[i]];
        }
        int wo = 0;
        int bo = 0;
        for (int l = 1; l < layers.length; l++) {
            weightOffset[l] = wo;
            biasOffset[l] = bo;
            wo += layers[l - 1] * layers[l];
            bo += layers[l];
        }
    }

    public int[] layers() {
        return layers.clone();
    }

    public int inputCount() {
        return layers[0];
    }

    public int outputCount() {
        return layers[layers.length - 1];
    }

    /** Runs the network and returns the shared output buffer. */
    public double[] forward(double[] inputs) {
        double[] first = activations[0];
        int count = Math.min(first.length, inputs.length);
        System.arraycopy(inputs, 0, first, 0, count);
        for (int l = 1; l < layers.length; l++) {
            double[] prev = activations[l - 1];
            double[] current = activations[l];
            int wo = weightOffset[l];
            int bo = biasOffset[l];
            for (int j = 0; j < current.length; j++) {
                double sum = biases[bo + j];
                int base = wo + j * prev.length;
                for (int i = 0; i < prev.length; i++) {
                    sum += prev[i] * weights[base + i];
                }
                current[j] = Math.tanh(sum);
            }
        }
        return activations[activations.length - 1];
    }

    /** Activation of a neuron after the last forward pass. */
    public double activation(int layer, int index) {
        if (layer < 0 || layer >= activations.length) {
            return 0;
        }
        double[] values = activations[layer];
        return index < 0 || index >= values.length ? 0 : values[index];
    }

    /** Weight between {@code input} of the previous layer and {@code neuron} of {@code layer}. */
    public double weight(int layer, int neuron, int input) {
        if (layer < 1 || layer >= layers.length) {
            return 0;
        }
        int prev = layers[layer - 1];
        if (neuron < 0 || neuron >= layers[layer] || input < 0 || input >= prev) {
            return 0;
        }
        return weights[weightOffset[layer] + neuron * prev + input];
    }

    public static int weightCount(int[] layers) {
        int count = 0;
        for (int l = 1; l < layers.length; l++) {
            count += layers[l - 1] * layers[l];
        }
        return count;
    }

    public static int biasCount(int[] layers) {
        int count = 0;
        for (int l = 1; l < layers.length; l++) {
            count += layers[l];
        }
        return count;
    }
}
