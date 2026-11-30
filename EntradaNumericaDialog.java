import javax.swing.*;
import java.awt.*;

public class EntradaNumericaDialog extends JDialog {

    private final JTextField[] campos = new JTextField[5];
    private double[] valores;
    private boolean confirmado = false;

    public EntradaNumericaDialog(Frame owner, String titulo) {
        super(owner, titulo, true); // 'true' torna a janela modal (bloqueia até fechar/confirmar)
        configurarJanela();
    }

    private void configurarJanela() {
        setLayout(new BorderLayout(10, 10));
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel painelCampos = new JPanel(new GridLayout(5, 2, 8, 8));
        painelCampos.setBorder(BorderFactory.createEmptyBorder(15, 15, 5, 15));

       
        painelCampos.add(new JLabel("Largura de entrada (mm)"));
        campos[0] = new JTextField(30);
        painelCampos.add(campos[0]);
        
        painelCampos.add(new JLabel("Espessura de entrada (mm)"));
        campos[1] = new JTextField(30);
        painelCampos.add(campos[1]);
        
        painelCampos.add(new JLabel("Espessura de saída (mm)"));
        campos[2] = new JTextField(30);
        painelCampos.add(campos[2]);
        
        painelCampos.add(new JLabel("diâmetro do cilindro (mm)"));
        campos[3] = new JTextField(30);
        painelCampos.add(campos[3]);
        
        painelCampos.add(new JLabel("Num. camadas na espessura"));
        campos[4] = new JTextField(30);
        painelCampos.add(campos[4]);
        

        JButton btnConfirmar = new JButton("Confirmar");
        JButton btnCancelar = new JButton("Cancelar");

        btnConfirmar.addActionListener(e -> aoConfirmar());
        btnCancelar.addActionListener(e -> dispose());

        JPanel painelBotoes = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        painelBotoes.add(btnCancelar);
        painelBotoes.add(btnConfirmar);

        add(painelCampos, BorderLayout.CENTER);
        add(painelBotoes, BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(null); // Centraliza na tela
    }

    private void aoConfirmar() {
        double[] lidos = new double[campos.length];

        try {
            for (int i = 0; i < campos.length; i++) {
                String texto = campos[i].getText().trim().replace(',', '.');
                if (texto.isEmpty()) {
                    throw new NumberFormatException("Campo vazio");
                }                
                lidos[i] = Double.parseDouble(texto);
            }
            this.valores = lidos;
            this.confirmado = true;
            dispose();
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(
                this,
                "Preencha todos os 5 campos com números válidos.",
                "Entrada inválida",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    /**
     * Exibe a janela e retorna os 5 números se o usuário confirmou,
     * ou null se ele cancelou ou fechou a janela.
     */
    public double[] solicitarNumeros() {
        setVisible(true);
        return confirmado ? valores : null;
    }
}
