/**
 * Vértice do elemento finito com coordenadas reais e deslocamentos.
 */
public class No {
    public final Vetor3D coordenada;
    public final double[] deslocamento; // ux, uy, uz

    public No(double x, double y, double z) {
        this.coordenada = new Vetor3D(x, y, z);
        this.deslocamento = new double[]{0.0, 0.0, 0.0};
    }

    public No(Vetor3D coord) {
        this.coordenada = coord;
        this.deslocamento = new double[]{0.0, 0.0, 0.0};
    }
}
