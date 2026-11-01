import Image from "next/image";
import Link from "next/link";

export default function Home() {
  return (
    <div className="min-h-screen bg-white">
      <header className="border-b border-gray-200">
        <nav className="mx-auto flex max-w-6xl items-center justify-between px-6 py-4">
          <div className="flex items-center gap-3">
            <Image
              src="/webby-mark.svg"
              alt="Webby"
              width={32}
              height={32}
              className="h-8 w-8"
            />
            <span className="text-lg font-medium">Webby</span>
          </div>
          <div className="flex items-center gap-8 text-sm">
            <Link href="#about" className="text-gray-700 hover:text-gray-900">
              About
            </Link>
            <Link href="#features" className="text-gray-700 hover:text-gray-900">
              Features
            </Link>
            <Link href="#docs" className="text-gray-700 hover:text-gray-900">
              Docs
            </Link>
            <Link href="#github" className="text-gray-700 hover:text-gray-900">
              GitHub
            </Link>
          </div>
        </nav>
      </header>

      <main>
        <section className="mx-auto max-w-6xl px-6 py-24">
          <div className="max-w-3xl">
            <h1 className="text-5xl font-normal leading-tight tracking-tight text-gray-900">
              In-app browser SDK for mobile applications
            </h1>
            <p className="mt-6 text-xl leading-relaxed text-gray-600">
              Drop-in WebView with gadget mode, session isolation, and URL policy controls.
            </p>
            <div className="mt-10 flex items-center gap-6">
              <Link
                href="#docs"
                className="border border-gray-900 px-6 py-2 text-sm text-gray-900 hover:bg-gray-900 hover:text-white transition-colors"
              >
                Documentation
              </Link>
              <Link
                href="#github"
                className="text-sm text-gray-700 hover:text-gray-900"
              >
                View on GitHub
              </Link>
            </div>
          </div>
        </section>

        <section id="features" className="mx-auto max-w-6xl px-6 py-16">
          <h2 className="text-2xl font-normal text-gray-900">Features</h2>
          <div className="mt-8 grid gap-12 sm:grid-cols-2 lg:grid-cols-3">
            <div>
              <h3 className="text-base font-normal text-gray-900">URL Policy Engine</h3>
              <p className="mt-2 text-sm leading-relaxed text-gray-600">
                Allow, block, and route rules with strict security enforcement.
              </p>
            </div>
            <div>
              <h3 className="text-base font-normal text-gray-900">Session Isolation</h3>
              <p className="mt-2 text-sm leading-relaxed text-gray-600">
                Cookies cleared on close for privacy and security.
              </p>
            </div>
            <div>
              <h3 className="text-base font-normal text-gray-900">Gadget Mode</h3>
              <p className="mt-2 text-sm leading-relaxed text-gray-600">
                Host app becomes a compact view for seamless navigation.
              </p>
            </div>
            <div>
              <h3 className="text-base font-normal text-gray-900">Timer Controls</h3>
              <p className="mt-2 text-sm leading-relaxed text-gray-600">
                Measure time spent with completion callbacks.
              </p>
            </div>
            <div>
              <h3 className="text-base font-normal text-gray-900">Branded UI</h3>
              <p className="mt-2 text-sm leading-relaxed text-gray-600">
                Customize toolbar and appearance to match your app.
              </p>
            </div>
            <div>
              <h3 className="text-base font-normal text-gray-900">Cross-platform</h3>
              <p className="mt-2 text-sm leading-relaxed text-gray-600">
                Android, iOS, React Native, Flutter, and Capacitor.
              </p>
            </div>
          </div>
        </section>

        <section id="docs" className="mx-auto max-w-6xl px-6 py-16">
          <h2 className="text-2xl font-normal text-gray-900">Documentation</h2>
          <div className="mt-6">
            <p className="text-sm text-gray-600">
              See the <Link href="https://github.com" className="text-gray-900 underline hover:no-underline">README</Link> and SDK documentation for integration details.
            </p>
          </div>
        </section>
      </main>

      <footer className="border-t border-gray-200">
        <div className="mx-auto flex max-w-6xl flex-col gap-4 px-6 py-8 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-3">
            <Image
              src="/webby-mark.svg"
              alt="Webby"
              width={24}
              height={24}
              className="h-6 w-6"
            />
            <span className="text-sm text-gray-600">Webby</span>
          </div>
          <p className="text-sm text-gray-500">
            © {new Date().getFullYear()} Webby
          </p>
        </div>
      </footer>
    </div>
  );
}
