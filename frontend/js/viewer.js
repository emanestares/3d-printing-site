import * as THREE from "three";
import { OrbitControls } from "three/addons/controls/OrbitControls.js";
import { STLLoader } from "three/addons/loaders/STLLoader.js";
import { OBJLoader } from "three/addons/loaders/OBJLoader.js";

const BLUEPRINT_BLUE = 0x0f4c81;
const GRID_LINE = 0x1e5fa8;
const GRID_FILL = 0xcfe0f5;

function baseScene(canvas) {
  const scene = new THREE.Scene();
  scene.background = new THREE.Color(0xfafcff);

  const camera = new THREE.PerspectiveCamera(45, canvas.clientWidth / canvas.clientHeight || 1, 0.1, 2000);
  camera.position.set(80, 70, 80);
  camera.lookAt(0, 0, 0);

  const renderer = new THREE.WebGLRenderer({ canvas, antialias: true });
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
  renderer.setSize(canvas.clientWidth, canvas.clientHeight, false);

  scene.add(new THREE.AmbientLight(0xffffff, 0.7));
  const dir = new THREE.DirectionalLight(0xffffff, 0.9);
  dir.position.set(1, 1.2, 1);
  scene.add(dir);

  return { scene, camera, renderer };
}

function centerAndScale(object, targetSize = 55) {
  const box = new THREE.Box3().setFromObject(object);
  const size = box.getSize(new THREE.Vector3());
  const center = box.getCenter(new THREE.Vector3());
  const maxDim = Math.max(size.x, size.y, size.z, 1e-6);
  const scale = targetSize / maxDim;

  // Scale is applied to local geometry before the position offset takes effect, so the offset
  // has to be computed in scaled units — otherwise the object ends up centered on the grid
  // plane (half buried) instead of resting on top of it.
  object.scale.setScalar(scale);
  object.position.set(-center.x * scale, -box.min.y * scale, -center.z * scale);

  return { size, scale };
}

function handleResize(canvas, camera, renderer) {
  const resize = () => {
    const { clientWidth, clientHeight } = canvas;
    if (clientWidth === 0 || clientHeight === 0) return;
    camera.aspect = clientWidth / clientHeight;
    camera.updateProjectionMatrix();
    renderer.setSize(clientWidth, clientHeight, false);
  };
  window.addEventListener("resize", resize);
  resize();
}

/**
 * Small decorative wireframe shape for the homepage hero — no model file required, purely
 * procedural "blueprint sketch" filler. Spins on its own, and is drag-to-orbit so the hero
 * isn't just a passive animation.
 */
export function initSampleViewer(canvasId) {
  const canvas = document.getElementById(canvasId);
  if (!canvas) return;

  const { scene, camera, renderer } = baseScene(canvas);
  scene.add(new THREE.GridHelper(160, 16, GRID_LINE, GRID_FILL));

  const geometry = new THREE.IcosahedronGeometry(30, 1);
  const wireMat = new THREE.MeshBasicMaterial({ color: BLUEPRINT_BLUE, wireframe: true });
  const mesh = new THREE.Mesh(geometry, wireMat);
  mesh.position.y = 20;
  scene.add(mesh);

  const controls = new OrbitControls(camera, renderer.domElement);
  controls.target.copy(mesh.position);
  controls.enableDamping = true;
  controls.dampingFactor = 0.08;
  controls.enableZoom = false;
  controls.enablePan = false;
  controls.minPolarAngle = Math.PI * 0.15;
  controls.maxPolarAngle = Math.PI * 0.65;
  controls.update();

  handleResize(canvas, camera, renderer);

  function animate() {
    requestAnimationFrame(animate);
    mesh.rotation.y += 0.006;
    mesh.rotation.x += 0.002;
    controls.update();
    renderer.render(scene, camera);
  }
  animate();
}

/**
 * Full STL/OBJ viewer with orbit controls, used on the standalone viewer page
 * and embedded in the order flow to preview an uploaded model.
 *
 * @param {string} canvasId - id of the <canvas> element to render into.
 * @param {{ url: string, format: "stl"|"obj" }} modelSource
 * @param {(info: { sizeMm: {x:number,y:number,z:number} }) => void} [onLoaded]
 */
export function initModelViewer(canvasId, modelSource, onLoaded) {
  const canvas = document.getElementById(canvasId);
  if (!canvas) return null;

  const { scene, camera, renderer } = baseScene(canvas);
  scene.add(new THREE.GridHelper(200, 20, GRID_LINE, GRID_FILL));

  const controls = new OrbitControls(camera, renderer.domElement);
  controls.enableDamping = true;

  const material = new THREE.MeshStandardMaterial({
    color: BLUEPRINT_BLUE,
    metalness: 0.05,
    roughness: 0.65,
  });

  handleResize(canvas, camera, renderer);

  function animate() {
    requestAnimationFrame(animate);
    controls.update();
    renderer.render(scene, camera);
  }
  animate();

  function load({ url, format }) {
    const loader = format === "obj" ? new OBJLoader() : new STLLoader();

    loader.load(
      url,
      (result) => {
        const object = format === "obj" ? result : new THREE.Mesh(result, material);
        if (format === "obj") {
          object.traverse((child) => {
            if (child.isMesh) child.material = material;
          });
        }
        const { size } = centerAndScale(object);
        scene.add(object);
        onLoaded?.({ sizeMm: { x: size.x, y: size.y, z: size.z } });
      },
      undefined,
      (err) => {
        console.error("Failed to load model", err);
        onLoaded?.({ error: true });
      }
    );
  }

  if (modelSource) load(modelSource);

  return { load, scene, camera, renderer };
}
