package pt.cubinglf.ui;

import java.util.List;

import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;
import pt.cubinglf.puzzle.Vec3;

/**
 * Base das vistas 3D: câmara, luzes, rodar com o rato (arrastar) e duplo clique para repor a vista.
 *
 * <p>Os filhos de {@link #model} usam as coordenadas dos puzzles (y para cima, frente em +z); no
 * JavaFX y é para baixo e a câmara olha para +z. A conversão (x, y, z) → (x, −y, −z) é uma rotação
 * de 180° em torno de x, por isso mantém o sentido das rotações (regra da mão direita).
 */
public abstract class View3D extends Pane {

    protected static final Color BODY = Color.web("#101114");

    /** Velocidade das animações (1 = normal, 2 = o dobro); escolhida nas Opções. */
    private static double speed = 1;

    public static void setSpeed(double s) {
        speed = Math.max(0.1, s);
    }

    /** Duração ajustada à velocidade escolhida. */
    protected static Duration ms(double millis) {
        return Duration.millis(Math.max(1, millis / speed));
    }

    private final Group world = new Group();
    /** Grupo nas coordenadas do puzzle. */
    protected final Group model = new Group();
    private final Rotate pitch = new Rotate(28, Rotate.X_AXIS);
    private final Rotate yaw = new Rotate(30, Rotate.Y_AXIS);
    private double defaultYaw = 30;
    private double defaultPitch = 28;
    private double dragX;
    private double dragY;

    protected View3D(double width, double height) {
        this(width, height, true);
    }

    /**
     * Com {@code use3d} falso não se cria a cena 3D: a subclasse desenha em 2D (como o Clock do
     * tutorial) e trata o arrastar em {@link #rotateBy} e a vista inicial em {@link #resetView}.
     */
    protected View3D(double width, double height, boolean use3d) {
        setPrefSize(width, height);
        setMinSize(width, height);
        setMaxSize(width, height);
        model.getTransforms().add(new Rotate(180, Rotate.X_AXIS));
        world.getTransforms().addAll(pitch, yaw);
        world.getChildren().add(model);

        AmbientLight ambient = new AmbientLight(Color.gray(0.62));
        PointLight light = new PointLight(Color.gray(0.55));
        light.setTranslateX(-3);
        light.setTranslateY(-4);
        light.setTranslateZ(-8);
        Group root = new Group(world, ambient, light);

        PerspectiveCamera camera = new PerspectiveCamera(true);
        camera.setFieldOfView(30);
        camera.setNearClip(0.1);
        camera.setFarClip(100);
        camera.setTranslateZ(-6.2);

        if (use3d) {
            SubScene sub = new SubScene(root, width, height, true, SceneAntialiasing.BALANCED);
            sub.setCamera(camera);
            sub.setFill(Color.TRANSPARENT);
            getChildren().add(sub);
        }

        setOnMousePressed(e -> {
            dragX = e.getSceneX();
            dragY = e.getSceneY();
        });
        setOnMouseDragged(e -> {
            rotateBy(e.getSceneX() - dragX, e.getSceneY() - dragY);
            dragX = e.getSceneX();
            dragY = e.getSceneY();
        });
        setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                resetView();
            }
        });
    }

    /** Arrastar o rato (píxeis). */
    protected void rotateBy(double dx, double dy) {
        yaw.setAngle(yaw.getAngle() - dx * 0.6);
        pitch.setAngle(Math.max(-89, Math.min(89, pitch.getAngle() + dy * 0.6)));
    }

    public void resetView() {
        yaw.setAngle(defaultYaw);
        pitch.setAngle(defaultPitch);
    }

    /** Muda a vista inicial (graus) e passa já para ela. */
    protected void setDefaultView(double yawDeg, double pitchDeg) {
        defaultYaw = yawDeg;
        defaultPitch = pitchDeg;
        resetView();
    }

    public abstract boolean isAnimating();

    public abstract void stopAnimation();

    /** Polígono convexo como malha (triangulado em leque), visível dos dois lados. */
    protected static MeshView mesh(List<Vec3> poly, double scale) {
        TriangleMesh m = new TriangleMesh();
        for (Vec3 v : poly) {
            m.getPoints().addAll((float) (v.x() * scale), (float) (v.y() * scale), (float) (v.z() * scale));
        }
        m.getTexCoords().addAll(0, 0);
        for (int i = 1; i + 1 < poly.size(); i++) {
            m.getFaces().addAll(0, 0, i, 0, i + 1, 0);
        }
        MeshView view = new MeshView(m);
        view.setCullFace(CullFace.NONE);
        return view;
    }

    protected static PhongMaterial material(int rgb) {
        PhongMaterial m = new PhongMaterial(Color.rgb((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF));
        m.setSpecularColor(Color.gray(0.15));
        m.setSpecularPower(24);
        return m;
    }

    protected static PhongMaterial bodyMaterial() {
        PhongMaterial body = new PhongMaterial(BODY);
        body.setSpecularColor(Color.gray(0.1));
        return body;
    }

    /** Autocolante: o polígono encolhido para o centro e afastado um pouco da superfície. */
    protected static List<Vec3> inset(List<Vec3> poly, Vec3 normal, double shrink, double lift) {
        Vec3 c = new Vec3(0, 0, 0);
        for (Vec3 v : poly) {
            c = c.add(v);
        }
        c = c.scale(1.0 / poly.size());
        double size = 0;
        for (Vec3 v : poly) {
            size = Math.max(size, v.sub(c).length());
        }
        java.util.List<Vec3> out = new java.util.ArrayList<>(poly.size());
        for (Vec3 v : poly) {
            out.add(c.add(v.sub(c).scale(shrink)).add(normal.scale(size * lift)));
        }
        return out;
    }
}
