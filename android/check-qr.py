from pathlib import Path
import subprocess

root = Path(__file__).resolve().parent
out = root.parent / 'build'
out.mkdir(exist_ok=True)
val_file = root / 'src/main/java/vn/landroplocal/transfer/LanValidation.java'
(out / 'Check.java').write_text('''
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import vn.landroplocal.transfer.LanValidation;

class Check {
    public static void main(String[] args) throws Exception {
        BufferedImage im = ImageIO.read(new File("build/qr-test.png"));
        int w = im.getWidth(), h = im.getHeight();
        byte[] y = new byte[w * h];
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) y[j * w + i] = (byte) (im.getRGB(i, j) & 255);
        String link = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new PlanarYUVLuminanceSource(y, w, h, 0, 0, w, h, false)))).getText();
        if (!LanValidation.valid(link.replace(":18765", ":8875"), true)) throw new Exception("PC QR mismatch");
        if (LanValidation.valid("http://8.8.8.8:8875", false)) throw new Exception("Public IP accepted");
        if (!LanValidation.validPeerQr("http://192.168.43.1:8875/#AbCdEf0123456789AbCdEf0123456789.lan")) throw new Exception("Peer QR rejected");
        if (LanValidation.validPeerQr("http://8.8.8.8:8875/#AbCdEf0123456789AbCdEf0123456789.lan")) throw new Exception("Public peer QR accepted");
        System.out.println("ZXing and Android address validation OK");
    }
}
''', encoding='utf-8')
subprocess.run(['javac', '-encoding', 'UTF-8', '-d', str(out), str(val_file)], check=True, cwd=root.parent)
subprocess.run(['java', '-cp', str(root / 'lib/core-3.5.3.jar') + ';' + str(out), str(out / 'Check.java')], check=True, cwd=root.parent)
