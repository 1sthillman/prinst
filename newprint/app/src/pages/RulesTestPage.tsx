import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { 
  collection, 
  addDoc, 
  updateDoc, 
  deleteDoc, 
  doc, 
  getDocs,
  serverTimestamp 
} from 'firebase/firestore';
import { db, auth, signInAsGuest } from '@/lib/firebase';
import { onAuthStateChanged } from 'firebase/auth';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { 
  ArrowLeft, 
  CheckCircle2, 
  XCircle, 
  Loader2,
  Shield,
  User,
  Trash2,
  Edit,
  Plus,
  Eye
} from 'lucide-react';
import { cn } from '@/lib/utils';
import { toast } from 'sonner';

interface TestResult {
  test: string;
  status: 'success' | 'error' | 'pending';
  message: string;
  timestamp: number;
}

export default function RulesTestPage() {
  const navigate = useNavigate();
  const [isAnonymous, setIsAnonymous] = useState(false);
  const [userId, setUserId] = useState<string | null>(null);
  const [testResults, setTestResults] = useState<TestResult[]>([]);
  const [isRunning, setIsRunning] = useState(false);
  const [testDonationId, setTestDonationId] = useState<string | null>(null);

  // Auth durumunu izle
  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, (user) => {
      if (user) {
        setIsAnonymous(user.isAnonymous);
        setUserId(user.uid);
      } else {
        setIsAnonymous(false);
        setUserId(null);
      }
    });
    
    return () => unsubscribe();
  }, []);

  // Test sonucu ekle
  const addTestResult = (test: string, status: 'success' | 'error' | 'pending', message: string) => {
    setTestResults(prev => [...prev, {
      test,
      status,
      message,
      timestamp: Date.now()
    }]);
  };

  // Anonymous giriş yap
  const handleAnonymousLogin = async () => {
    try {
      await signInAsGuest();
      toast.success('Anonymous giriş başarılı');
    } catch (error) {
      toast.error('Anonymous giriş hatası');
      console.error(error);
    }
  };

  // Çıkış yap
  const handleLogout = async () => {
    try {
      await auth.signOut();
      setTestDonationId(null);
      setTestResults([]);
      toast.info('Çıkış yapıldı');
    } catch (error) {
      toast.error('Çıkış hatası');
      console.error(error);
    }
  };

  // Tüm testleri çalıştır
  const runAllTests = async () => {
    if (!userId) {
      toast.error('Lütfen önce giriş yapın');
      return;
    }

    setIsRunning(true);
    setTestResults([]);
    setTestDonationId(null);

    try {
      // TEST 1: Okuma (READ)
      try {
        const snapshot = await getDocs(collection(db, 'donations'));
        addTestResult(
          'Okuma Testi', 
          'success', 
          `✅ ${snapshot.size} bağış başarıyla okundu`
        );
      } catch (error: any) {
        addTestResult('Okuma Testi', 'error', `❌ ${error.message}`);
      }

      await new Promise(r => setTimeout(r, 500));

      // TEST 2: Oluşturma (CREATE)
      try {
        const docRef = await addDoc(collection(db, 'donations'), {
          donorName: 'Test Kullanıcı',
          amount: 10,
          message: 'Firebase Rules Test',
          isBanner: false,
          status: 'pending',
          createdAt: new Date().toISOString(),
          userId: userId
        });
        setTestDonationId(docRef.id);
        addTestResult(
          'Oluşturma Testi', 
          'success', 
          `✅ Test bağışı oluşturuldu (ID: ${docRef.id.substring(0, 8)}...)`
        );
      } catch (error: any) {
        addTestResult('Oluşturma Testi', 'error', `❌ ${error.message}`);
        setIsRunning(false);
        return;
      }

      await new Promise(r => setTimeout(r, 500));

      // TEST 3: Güncelleme (UPDATE)
      if (testDonationId) {
        try {
          await updateDoc(doc(db, 'donations', testDonationId), {
            status: 'printing',
            updatedAt: serverTimestamp()
          });
          addTestResult(
            'Güncelleme Testi', 
            'success', 
            '✅ Status "printing" olarak güncellendi'
          );
        } catch (error: any) {
          addTestResult('Güncelleme Testi', 'error', `❌ ${error.message}`);
        }

        await new Promise(r => setTimeout(r, 500));

        // TEST 4: Tekrar Güncelleme
        try {
          await updateDoc(doc(db, 'donations', testDonationId), {
            status: 'completed',
            printedAt: new Date().toISOString(),
            updatedAt: serverTimestamp()
          });
          addTestResult(
            'Güncelleme Testi 2', 
            'success', 
            '✅ Status "completed" olarak güncellendi'
          );
        } catch (error: any) {
          addTestResult('Güncelleme Testi 2', 'error', `❌ ${error.message}`);
        }

        await new Promise(r => setTimeout(r, 500));

        // TEST 5: Silme (DELETE)
        try {
          await deleteDoc(doc(db, 'donations', testDonationId));
          addTestResult(
            'Silme Testi', 
            'success', 
            '✅ Test bağışı başarıyla silindi'
          );
          setTestDonationId(null);
        } catch (error: any) {
          addTestResult('Silme Testi', 'error', `❌ ${error.message}`);
        }
      }

    } catch (error) {
      console.error('Test hatası:', error);
    } finally {
      setIsRunning(false);
    }
  };

  // Test sonuçlarını temizle
  const clearResults = () => {
    setTestResults([]);
    setTestDonationId(null);
  };

  // Başarı oranı hesapla
  const successRate = testResults.length > 0
    ? (testResults.filter(r => r.status === 'success').length / testResults.filter(r => r.status !== 'pending').length) * 100
    : 0;

  return (
    <div className="min-h-screen bg-background pb-20">
      {/* Header */}
      <header className="sticky top-0 z-10 bg-background/95 backdrop-blur border-b">
        <div className="p-4 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <button 
              onClick={() => navigate('/')} 
              className="p-2 rounded-lg hover:bg-muted transition-colors"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
            <div>
              <h1 className="text-xl font-bold">Firebase Rules Test</h1>
              <p className="text-xs text-muted-foreground">
                Güvenlik kurallarını test edin
              </p>
            </div>
          </div>
          
          <Shield className="w-8 h-8 text-primary" />
        </div>
      </header>

      <main className="p-4 space-y-6">
        {/* Auth Status */}
        <Card className={cn(
          "border-2",
          userId ? "border-green-500 bg-green-500/5" : "border-orange-500 bg-orange-500/5"
        )}>
          <CardContent className="p-4">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-3">
                <div className={cn(
                  "w-12 h-12 rounded-full flex items-center justify-center",
                  userId ? "bg-green-500/20" : "bg-orange-500/20"
                )}>
                  <User className={cn(
                    "w-6 h-6",
                    userId ? "text-green-600" : "text-orange-600"
                  )} />
                </div>
                <div>
                  <p className="font-medium">
                    {userId ? 'Giriş Yapıldı' : 'Giriş Yapılmadı'}
                  </p>
                  <p className="text-sm text-muted-foreground">
                    {userId 
                      ? `${isAnonymous ? 'Anonymous' : 'Kayıtlı'} Kullanıcı`
                      : 'Test için giriş yapın'
                    }
                  </p>
                  {userId && (
                    <p className="text-xs text-muted-foreground mt-1">
                      ID: {userId.substring(0, 12)}...
                    </p>
                  )}
                </div>
              </div>
              
              {userId ? (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={handleLogout}
                  className="text-red-600 hover:bg-red-50"
                >
                  Çıkış
                </Button>
              ) : (
                <Button
                  onClick={handleAnonymousLogin}
                  size="sm"
                >
                  Anonymous Giriş
                </Button>
              )}
            </div>
          </CardContent>
        </Card>

        {/* Test Controls */}
        <Card>
          <CardHeader>
            <CardTitle>Test Kontrolleri</CardTitle>
            <CardDescription>
              Firebase Rules'u test etmek için testleri çalıştırın
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            <Button
              onClick={runAllTests}
              disabled={!userId || isRunning}
              className="w-full"
              size="lg"
            >
              {isRunning ? (
                <>
                  <Loader2 className="w-5 h-5 mr-2 animate-spin" />
                  Testler Çalışıyor...
                </>
              ) : (
                <>
                  <Shield className="w-5 h-5 mr-2" />
                  Tüm Testleri Çalıştır
                </>
              )}
            </Button>

            {testResults.length > 0 && (
              <Button
                onClick={clearResults}
                variant="outline"
                className="w-full"
                disabled={isRunning}
              >
                <Trash2 className="w-4 h-4 mr-2" />
                Sonuçları Temizle
              </Button>
            )}
          </CardContent>
        </Card>

        {/* Test Results */}
        {testResults.length > 0 && (
          <>
            {/* Success Rate */}
            <Card className="border-2 border-primary">
              <CardContent className="p-4">
                <div className="flex items-center justify-between">
                  <div>
                    <p className="text-sm text-muted-foreground">Başarı Oranı</p>
                    <p className="text-3xl font-bold text-primary">
                      {successRate.toFixed(0)}%
                    </p>
                  </div>
                  <div className="text-right">
                    <p className="text-sm text-muted-foreground">Toplam Test</p>
                    <p className="text-2xl font-bold">
                      {testResults.filter(r => r.status !== 'pending').length}
                    </p>
                  </div>
                </div>
              </CardContent>
            </Card>

            {/* Results List */}
            <Card>
              <CardHeader>
                <CardTitle>Test Sonuçları</CardTitle>
              </CardHeader>
              <CardContent className="space-y-3">
                {testResults.filter(r => r.status !== 'pending').map((result, index) => (
                  <div
                    key={index}
                    className={cn(
                      "p-4 rounded-lg border-2 transition-all",
                      result.status === 'success' && "border-green-500 bg-green-500/5",
                      result.status === 'error' && "border-red-500 bg-red-500/5"
                    )}
                  >
                    <div className="flex items-start gap-3">
                      <div className={cn(
                        "w-10 h-10 rounded-full flex items-center justify-center flex-shrink-0",
                        result.status === 'success' && "bg-green-500/20",
                        result.status === 'error' && "bg-red-500/20"
                      )}>
                        {result.status === 'success' && <CheckCircle2 className="w-5 h-5 text-green-600" />}
                        {result.status === 'error' && <XCircle className="w-5 h-5 text-red-600" />}
                      </div>
                      
                      <div className="flex-1 min-w-0">
                        <p className="font-medium">{result.test}</p>
                        <p className="text-sm text-muted-foreground mt-1">
                          {result.message}
                        </p>
                        <p className="text-xs text-muted-foreground mt-2">
                          {new Date(result.timestamp).toLocaleTimeString('tr-TR')}
                        </p>
                      </div>
                    </div>
                  </div>
                ))}
              </CardContent>
            </Card>
          </>
        )}

        {/* Test Açıklamaları */}
        <Card>
          <CardHeader>
            <CardTitle>Test Edilen İşlemler</CardTitle>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="flex items-start gap-3 p-3 rounded-lg bg-muted/50">
              <Eye className="w-5 h-5 text-blue-600 mt-0.5" />
              <div>
                <p className="font-medium text-sm">Okuma (READ)</p>
                <p className="text-xs text-muted-foreground">
                  Donations collection'dan veri okuma
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3 p-3 rounded-lg bg-muted/50">
              <Plus className="w-5 h-5 text-green-600 mt-0.5" />
              <div>
                <p className="font-medium text-sm">Oluşturma (CREATE)</p>
                <p className="text-xs text-muted-foreground">
                  Yeni test bağışı oluşturma
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3 p-3 rounded-lg bg-muted/50">
              <Edit className="w-5 h-5 text-orange-600 mt-0.5" />
              <div>
                <p className="font-medium text-sm">Güncelleme (UPDATE)</p>
                <p className="text-xs text-muted-foreground">
                  Status değişikliği (pending → printing → completed)
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3 p-3 rounded-lg bg-muted/50">
              <Trash2 className="w-5 h-5 text-red-600 mt-0.5" />
              <div>
                <p className="font-medium text-sm">Silme (DELETE)</p>
                <p className="text-xs text-muted-foreground">
                  Test bağışını silme
                </p>
              </div>
            </div>
          </CardContent>
        </Card>

        {/* Info */}
        <Card className="border-blue-500/50 bg-blue-500/5">
          <CardContent className="p-4">
            <div className="flex gap-3">
              <Shield className="w-5 h-5 text-blue-600 flex-shrink-0 mt-0.5" />
              <div className="text-sm text-muted-foreground">
                <p className="font-medium text-foreground mb-1">
                  Firebase Rules Testi
                </p>
                <p>
                  Bu sayfa, Firebase güvenlik kurallarınızın doğru çalışıp çalışmadığını test eder.
                  Anonymous kullanıcı olarak giriş yapıp tüm CRUD işlemlerini test edebilirsiniz.
                </p>
              </div>
            </div>
          </CardContent>
        </Card>
      </main>
    </div>
  );
}
