import java.util.List;

/**
 * Encapsula o resultado da redução do sistema.
 */
public class ResultadoReduzido {

    private final double[][] A_reduzido;
    private final double[] b_reduzido;
    private final List<Integer> dofsLivres;
    private final boolean[] ePrescrito;
    private final double[] valorPrescrito;

    public ResultadoReduzido(double[][] a_reduzido, double[] b_reduzido,
                           List<Integer> dofsLivres, boolean[] ePrescrito, double[] valorPrescrito) {
        this.A_reduzido = a_reduzido;
        this.b_reduzido = b_reduzido;
        this.dofsLivres = List.copyOf(dofsLivres);
        this.ePrescrito = ePrescrito.clone();
        this.valorPrescrito = valorPrescrito.clone();
    }

    public double[][] getA() { return A_reduzido; }
    public double[] getB() { return b_reduzido; }
    public int getTamanhoReduzido() { return A_reduzido.length; }
    public List<Integer> getDofsLivres() { return dofsLivres; }

    /**
     * Reconstrói o vetor solução completo (incluindo os DOFs prescritos).
     * @param x_livre Solução do sistema reduzido
     * @return Vetor completo x[0..n-1]
     */
    public double[] reconstruirSolucaoCompleta(double[] x_livre) {
        int n = ePrescrito.length;
        double[] x_completo = new double[n];

        int ptr = 0;
        for (int i = 0; i < n; i++) {
            if (ePrescrito[i]) {
                x_completo[i] = valorPrescrito[i];
            } else {
                x_completo[i] = x_livre[ptr++];
            }
        }
        return x_completo;
    }
}
