import { useEffect, useMemo, useRef } from "react";
import { Animated, StyleSheet, View } from "react-native";
import { radius, spacing, useAppTheme, type AppColors } from "../theme";

/** Centered spinner for full-screen/section loading - unchanged behavior, just themed. */
export function LoadingState() {
  const { colors } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors), [colors]);
  return (
    <View style={styles.center}>
      <SkeletonRow />
      <SkeletonRow width="80%" />
      <SkeletonRow width="60%" />
    </View>
  );
}

/** A single pulsing placeholder bar, used to build list-item skeletons. */
export function SkeletonRow({ width = "100%", height = 64 }: { width?: number | string; height?: number }) {
  const { colors } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors), [colors]);
  const opacity = useRef(new Animated.Value(0.5)).current;

  useEffect(() => {
    const loop = Animated.loop(
      Animated.sequence([
        Animated.timing(opacity, { toValue: 1, duration: 650, useNativeDriver: true }),
        Animated.timing(opacity, { toValue: 0.5, duration: 650, useNativeDriver: true }),
      ]),
    );
    loop.start();
    return () => loop.stop();
  }, [opacity]);

  return <Animated.View style={[styles.skeletonRow, { width, height, opacity } as object]} />;
}

export function SkeletonList({ count = 4 }: { count?: number }) {
  const { colors } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors), [colors]);
  return (
    <View style={styles.list}>
      {Array.from({ length: count }).map((_, index) => (
        <SkeletonRow key={index} />
      ))}
    </View>
  );
}

const makeStyles = (colors: AppColors) =>
  StyleSheet.create({
    center: { paddingTop: spacing.xl, paddingHorizontal: spacing.lg },
    list: { paddingHorizontal: spacing.lg, paddingTop: spacing.md },
    skeletonRow: {
      backgroundColor: colors.skeleton,
      borderRadius: radius.md,
      marginBottom: spacing.sm,
    },
  });
