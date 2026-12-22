package hook.killfx.look.fx;

/** Takes the corners of triangles: place, picture, color and two values for the shader. */
public interface VertexSink {
    void v(float x, float y, float z, float u, float v, float r, float g, float b, float a, float part, float k);
}
