/**
 * Encapsula a informação de deslocamento prescrito para um ponto.
 */
public class DeslocamentoPrescrito {

    private int p;
    private double[] ponto;
    private final boolean[] fixo;   // fixo[0]=x, fixo[1]=y, fixo[2]=z
    private final double[] desloc;  // desloc[0]=u_x, desloc[1]=u_y, desloc[2]=u_z
    private boolean contato;
    
    public DeslocamentoPrescrito(int p, double[] ponto, boolean[] fixo, double[] desloc, boolean contato) {
        this.p = p;
        this.ponto = ponto;
        this.fixo = fixo.clone();
        this.desloc = desloc.clone();
        this.contato = contato;
        
    }
  
    public int getP() {return p;}
    public double[] getPonto() { return ponto; }
    public boolean[] getFixo() { return fixo.clone(); }
    public double[] getDeslocamento() { return desloc.clone(); }
    public boolean getContato() { return contato; }
      

    /**
     * Retorna o deslocamento prescrito para o DOF d (0=x, 1=y, 2=z).
     * Se não prescrito, retorna Double.NaN.
     */
    public double getDeslocamentoParaDOF(int d) {
        if (d < 0 || d > 2) throw new IllegalArgumentException("DOF fora de [0,2]");
        return fixo[d] ? desloc[d] : Double.NaN;
    }
}
